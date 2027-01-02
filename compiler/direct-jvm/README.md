# Direct Kotlin/JVM experiment

This is a standalone research compiler for a subset of Kotlin/JVM. Keep
the standard Kotlin compiler for builds: this one rejects many valid
programs and can accept invalid ones. It does not run compiler plugins and
has no diagnostics or incremental compilation. It does the work of the
plugins for kotlinx.serialization, Compose and Poko itself. "Gradle plugin"
describes how a build tries it and falls back to the standard compiler.

There are two compilers here. `core` is the one under development, and
"The core compiler" describes it. The older one resolves with `src` and
writes classes with `backend`. It covers a small subset with output equal
to K2 byte for byte, and `check.sh`, `audit.sh` and `benchmark.sh` run
it. It goes away when `core` covers its fixtures. `core` uses only
K2's parser from `src`, for the files that its own parser does not read.

The front end in `src` builds an index over an immutable classpath and resolves
fresh sources on one worker. The JVM backend in `backend` writes classes
and metadata with ASM. The worker publishes the complete directory in one
atomic move. The output path must be unused and exclusively owned.
Both compilers reuse Kotlin's parser, metadata utilities and shaded ASM.
Neither runs FIR or loads reference output during direct compilation.

## Role

The compiler is a fast path beside K2, not a replacement. It refuses any
program it is not sure about. K2 then compiles that program, and K2
reports every diagnostic. The caller has to start K2, as the Gradle
plugin does. "Upstream soundness check" tests the rule for `core`. The
older compiler does not follow it.

## The core compiler

`DirectCompiler.compile` takes a classpath, a module name, sources and
options, and returns the class files. It throws `Decline` with a reason
when it does not support or cannot prove something. One such place
declines the whole module. Java files among the sources only tell their
declarations, as with K2: the caller compiles them with `javac`. The
compiler declines a standard library from before Kotlin 1.8.20.
Several threads can use one `DirectCompiler`, each for a module of its
own. It keeps the symbols of the last 32 class paths as long as the files
there have the same sizes and times. Class paths share the list of what is
in a jar. `DirectCompiler(threads, free)` takes
the most threads for one module, 2 by default, and a semaphore with the
processors that all of them share.

`Options` reads the arguments of the K2 command line and declines each
one that it does not follow:

* `-jvm-target` from 1.8 to 25, `-Xjdk-release` for the same version, and
  `-jdk-home` for a JDK with modules. Without them the compiler writes
  class files for Java 25 and sees the JDK it runs on.
* `-jvm-default` with `enable` or `no-compatibility`, `-Xlambdas`,
  `-Xsam-conversions`, `-Xassertions`, and `-Xno-param-assertions` with
  its two siblings for calls and receivers.
* `-progressive`, `-Xexplicit-api`, `-Xreturn-value-checker`,
  `-Xconsistent-data-class-copy-visibility`, `-Xcollection-literals`,
  `-Xname-based-destructuring` and `-Xjsr305`. With
  `-Xjsr305=strict` it declines a library whose annotations have a
  nickname or a default of JSR 305.
* `-opt-in` and `-Xfriend-paths`.
* `-language-version` and `-api-version` with the version that the
  language has anyway.
* `-Xplugin` for the plugins of kotlinx.serialization, Compose and Poko.
  "Serialization", "Compose" and "Poko" have more.
* `-Xmulti-platform` with `-Xfragments`, `-Xfragment-sources`,
  `-Xfragment-refines` and `-Xexpect-actual-classes`, which tell the
  source sets of a multiplatform module. "Multiplatform modules" has more.
* `-XXLanguage` and the options that are other names for language
  features, only for what the language has anyway or only warns about.
* Options that only change warnings. The compiler gives none, so the
  warnings of an accepted module are lost. `-Werror` and an error level
  for a warning are declined for this reason.

The steps are:

1. `Syntax.kt` packs the parsed files into arrays, and `Shape.kt` declines
   syntax that the compiler does not know.
2. `Library.kt`, `KotlinClasses.kt` and `JavaClasses.kt` load symbols from
   the classpath on first use. The JDK and the standard library stay
   loaded between compilations. `JavaSyntax.kt` reads the declarations
   of Java sources and skips bodies. `JavaSources.kt` gives them the
   shape of class files, so that `JavaClasses.kt` reads both alike, and
   `JavaConstants.kt` computes constants and annotation arguments.
3. `Source.kt` and `SourceClass.kt` declare the symbols of the module.
4. `Bodies.kt`, `Calls.kt`, `Inference.kt` and `Flow.kt` resolve bodies
   into the typed tree of `Tree.kt`. `Contracts.kt` reads what a function
   promises its callers. `Checks.kt` looks for programs that
   K2 rejects. `Constants.kt` evaluates constants with the operations
   of K2.
5. `Closures.kt` finds what local code captures.
6. `Classes.kt`, `Inherited.kt`, `Emit.kt` and `Inline.kt` write the
   classes, and `Metadata.kt` and `Signatures.kt` describe them to Kotlin
   and Java. `Message.kt` writes the messages of the metadata without the
   builders of Protocol Buffers. `Copies.kt` copies the classes in the body of a library's
   inline function, and drops the null checks of a lambda that the call
   leaves out. `Suspend.kt` marks the suspension points of a
   coroutine as K2 does. `CodeFlow.kt` finds what the code needs at each
   of them, and `StateMachine.kt` splits it there into the state machine
   that K2 makes. A reference to a suspend function has none: it hands
   its continuation over and returns what it gets.

A new construct needs a rule for each way K2 can reject it. Without the
rule, decline. A type that depends on inference can be open until the
class is written, so read it through `settled`.

Files are parsed, resolved, checked and written in parallel. A module of
at least 150,000 characters gets a second thread in each of these phases
if a processor is free then. Two threads are 1.5 to 1.9 times as fast as
one and take no more time of the processors in total. A third one and
those after it add less and less, where another module would make full use
of them. The number of threads changes neither the bytes nor the reason to
decline: `Crew.kt` returns results in the order of the files, and of
several failures the one of the first file. `Module.resolveBodies` has
these phases:

1. One thread settles what one file can ask of another: headers,
   annotations, inferred types of everything that is not private,
   constants and contracts. This also fills the lazy parts of the symbols.
2. The bodies of each file are resolved by one thread. The body of a
   declaration in another file is out of reach, and asking for a type that
   needs it declines.
3. Each file is checked, which can read the bodies of all of them.

`ModuleEmitter` names the classes, then writes files in parallel. What one
file needs in a class of another, such as an accessor, it only records,
and one thread adds it when all files are written. New code keeps to these
rules:

* The order in which declarations are resolved does not change a result.
* A body learns about others only through their symbols and through
  `inferResult`, `inferType`, `constant`, `explicitField` and `contract`.
* What resolving a body stores in a symbol, no other file reads before all
  bodies are resolved.
* A lazy part of a symbol is settled in the first phase, or it uses
  `LazyThreadSafetyMode.PUBLICATION`. A flag for cycles belongs to the
  resolver that asks, not to the symbol.
* State that files share is final or in a concurrent map. A name with a
  number in it is numbered within its file.
* Options are one immutable object for each compilation.
* The emitter reads the typed tree and does not write to it.

`compile` also takes what came out of an earlier version of the module. It
then does not parse a file with the same text again, and keeps the classes
of all files for which the changes mean nothing. Files can also be new or
gone. `Changes` finds the files to compile from the sources alone:

* `Outline` lists the declarations of a file, without what no other file
  sees: the body of a function or accessor that is not inline and has a
  written type, and the value of a property with one that is not `const`.
* A declaration is another one if its text is, blanks and comments aside,
  or if it mentions the name of one that is. So the type that a function
  gets from its body is followed through the names there.
* A file is compiled if it mentions such a name, or if it has a class below
  one that got other members. A change below a sealed class changes that.
* A private declaration that is still there can only change its own file.
* Some names work without being written: those of operators, `invoke`,
  `toString` and a few more. If one of them changes, or a name that the
  Java files of the module mention, or an annotation of the file, the whole
  module is compiled. So it is if more than half of it would be.

Any new way for code to depend on a declaration without a mention of its
name needs a rule in `Changes`. The module gets new symbols for all
declarations, and the files to compile get their bodies and classes as
always. This relies on these rules:

* `SourceFile.expands` has every file whose inline functions a file uses,
  or whose classes have an accessor for it. Those files get their bodies
  too, and a file is compiled again with any that it expands, since it has
  copies of code whose lines can be others now.
* A class can also need the annotations of what it inherits. They are
  evaluated without the bodies there.
* On one thread, the files that stay as they are evaluate annotations and
  find types in bodies only when something asks for them. Two threads
  settle all of that before, as for a whole module.
* Whatever else a file reads from the bodies or the unfinished classes of
  another has to go into `expands`, or it has to decline when it is not
  there. A decline or a failure only means that the whole module is
  compiled.

A changed library does not always mean anything for the module either.
`ClassPath` notes all that it is asked in its `Inquiries`: the files that
it read, those that it did not have, the packages, and the methods whose
code the module has copies of. `ReadFiles` keeps what it read as long as
there is enough memory. When jars or directories are others than before,
each of those files is compared with what it is now. `LibraryComparison`
turns what is different into names for `Changes`:

* A member or top-level declaration that is another one counts under its
  Kotlin name. Its code only matters for a module that has a copy of it.
* If a class is another one as a whole, that goes for all that mentions it
  in the library too. So a module that gets a value of the class from some
  function has the name of that function among the changed ones.
* So it is for a class that gets another operator. Code can call it
  without its name, but needs a value of the class for that.
* The classes below one with other members inherit these.

`Description` has all that a class file says to the compiler. It reads the
metadata through a list of all fields, and a field that is not in this list
means that the whole module is compiled. So do an operator outside a class,
another annotation of a Java package, and with its plugin anything in the
serialization library. This relies on two rules:

* A `Library` learns about its class path through `ClassPath` alone, and
  only from methods that note the question.
* A library can answer from what it has loaded for another module. So the
  notes belong to the class path, and a module takes over all of them.

A statement more or less in one file took a tenth of the time for the whole
module, for modules of 300,000 to 1.5 million characters: 8 to 24
milliseconds on one thread. It takes about 13 bytes of memory for each
character to keep a module. It took 30 milliseconds to find out that a
library of 600,000 characters with other code in all its methods means
nothing, and 7 of 94 files were compiled after a change of one of its
central classes.

### Multiplatform modules

A Gradle build gives the compiler the common source sets of a module
together with those for the JVM. K2 resolves common code against the
`expect` declarations and then replaces them. This compiler resolves the
module once with each `expect` replaced by its `actual`, and writes the
classes from that. `ExpectActual.kt` finds the pairs and declines those that
do not match by the rules of K2.

Common code must also be valid without the platform, and must mean the
same there. So the files that each common source set sees are resolved a
second time as a module of their own, without the source sets that refine
it. `Agreement.kt` then compares both typed trees of every common file. A
call with another target, another type or another smart cast declines the
module. This is why valid programs can be refused, for example when common
code calls a function that has a better overload for the JVM.

A common source set sees the class path of the JVM, as it does with K2
unless the build asks for separate compilation. The compiler declines the
options of that. It also declines:

* a default argument in an `actual`, in an `expect` annotation class, or
  in an `expect` class or for an inherited member that an alias stands for
* an `expect` class with nested classes whose `actual` is an alias. K2
  accepts it and the program fails when it runs
* `expect actual` on one declaration, and an `expect` data object

Annotations such as `JsName`, which the standard library only has for other
platforms, are fine in common code and leave no trace in the class files.

### Differences from K2

Class files have the declarations, metadata and generic signatures of K2,
but not its exact bytes. The known differences are:

* A debugger sees the variables of a method and of the lambdas that are
  inlined into it, but not those of the inline functions, which K2 names
  like `x$iv`. Some methods that no source code stands for, such as the
  constructor of a coroutine, have no names of parameters.
* The classes of a file form a nest from Java 11 on, so that nothing needs
  the `access$` methods with which K2 reaches private members. For an
  older version they are there, but can have other names.
* A class in the code of an inline function of the module is used where it
  is, unless it depends on a reified type argument. K2 makes another one
  for each call.
* The methods of lambdas have other numbers in their names.
* There is no SMAP, so a debugger sees inlined code at its call site. The
  annotation `SourceDebugExtension` with a copy of it is missing too.
* `InnerClasses` leaves out classes that the code only refers to.
* `val x by ::y` and `val x by SomeObject` keep a delegate field, where K2
  adds a static `getX$delegate` method.
* The constructor of a local class can take captured values in another order.
* A class that implements `Cloneable` without a `clone` of its own gets no
  public `clone`.
* Rare classes that extend a Java collection or join two builtin
  collections get other bridges.
* A reference that stands for a Kotlin functional interface, or for one of
  Java in a public inline function, is a class for the function and another
  one for the interface. K2 makes one class of both.
* The JVM starts a `main` that suspends through a lambda, for which K2 makes a
  class.
* With `-Xlambdas=class` the fields of captured values have no generic type.
* Metadata leaves out the parameter names in the inferred type of a
  callable reference.
* Metadata can have overloads that a class delegates in another order.
* A `when` over an enum has no `WhenMappings` class. It compares with the
  entries themselves.
* Metadata leaves out the annotations that Java code writes on a type when
  Kotlin code infers that type.
* Metadata can bound the inferred type of a Java collection another way.
* Metadata can name the alias of an inferred type where K2 has only the
  type, or have only the type where K2 names the alias.
* Metadata leaves out the JVM signature of a function where its types already
  give the same one, which K2 sometimes writes for an inferred alias.
* Metadata names the alias of a parameter type in the underlying type of an
  alias for a function type that suspends. K2 has the type itself there.
* Metadata says of fewer properties that a constant initializes them.
* The metadata of an override can ask callers to use its result where K2 sees
  only the parents of an `expect` interface, which do not ask for that.
* The field for a protected companion object is public.
* The synthetic method for the defaults of a local function can have another
  number in its name.
* An inline function that makes a class of its own is called when no lambda
  has to be expanded, so its library decides whether assertions are on.
* A null that an unchecked cast hides in the type of a primitive can fail
  where K2 passes it on, or be passed on where K2 fails.

K2 2.5.0 compiles a few programs into code that fails or that mixes up a
value and its box. There is no right behavior to follow, so the compiler
declines them:

* An array of a type parameter bounded by a value class, and an inlined
  lambda that takes or returns such a type. In a string template and in the
  `toString` of a data class K2 shows the wrapped value of such a type,
  which the compiler does as well.
* A lambda that suspends and has 22 or more parameters.

A lambda with more than 22 parameters works, but a cast of it to its own type
or a check for that type throws an `AbstractMethodError`, as with K2.

A build can use the classes where K2's would go, with these limits:

* K2 does not inline from a newer class file, so what uses the module has
  to target the same version of Java or a later one.
* No compiler plugin runs. The compiler declines a module with an
  `-Xplugin` option for any but those for kotlinx.serialization,
  Compose and Poko. The caller must not leave the option out for a module that needs a plugin: the plugin's
  work would then be missing in silence.
* The compiler gives no warnings. K2 has some for many modules that this
  compiler accepts, and they are lost.
* The `transformJvm` step of atomicfu looks for the exact instructions of
  K2 and breaks these class files. Without the step the same code runs on
  the classes of the atomicfu library.

## Serialization

With `-Xplugin` and the jar of the serialization plugin, `core` generates
the serializers. It goes by the name of the file and does not load the
jar. It follows the plugin of Kotlin 2.5.0. `core/Serialization.kt` has
the rules and `core/SerialEmit.kt` writes the code. The serializers read
and write the same data as those of the plugin. The compiler declines:

* `@Serializer`, `@KeepGeneratedSerializer` and `@MetaSerializable`
* an annotation class with `@SerialInfo` or `@InheritableSerialInfo` that
  the module declares
* a serializable class that is local or inner, that has no primary
  constructor or that is a companion object
* a serializable superclass from a library, and an enum from a library
  that has `@SerialName` on an entry and no serializer
* the serializer of a type of which nothing is known at run time

Where the code of the plugin fails when it runs, because it calls what is
private in another class, the compiler declines too.
`tests/serialization/refused.txt` lists the tested cases.

Run `bash serial.sh` from this directory to compile each program in
`testData/serialization` with both compilers and compare what it prints. A
valid program that the compiler declines has to be in the list of refused
ones, and one that K2 refuses has to be declined. `SERIALIZATION` names
another version of the library than 1.11.0, which has to be in the local
Gradle cache.

## Compose

With `-Xplugin` and the jar of the Compose plugin, `core` rewrites
composable code as the plugin of Kotlin 2.5.0 does, and marks which classes
are stable. Like the serialization plugin, it goes by the name of the file.
The code runs and recomposes the same parts as with K2, but the groups and
their keys differ. `core` has the work in these files:

* `Composing.kt`: the code of composable functions and lambdas, and the
  calls in them
* `ComposeSpots.kt`: what the code around a place asks of it, such as a
  group for a branch
* `ComposeRuntime.kt`: what the JVM sees of a composable function, and the
  calls of the runtime
* `Stability.kt`: the field `$stable` and the annotation
  `StabilityInferred` of a class. A wrong mark would make the code of
  another module skip work that it has to do, so the marks are those of K2

The compiler declines:

* what the plugin reports as an error, such as a composable call in a `try`
* composable delegates of the module, composable properties of a value
  class or with a setter, and lambdas with other annotations than
  `@Composable`
* a reference to a composable function that holds a value, such as
  `value::Row`, if the function has parameters. K2 tells it which
  parameters have changed by the wrong place, so it can keep an old value
* a composable lambda with 10, 19 or 20 parameters, and a type parameter
  that is bound by a composable function type. K2 crashes for some of them,
  or its code fails when it runs
* a class whose mark depends on one without a mark. K2 writes code that
  reads the missing field and fails when it runs
* a runtime that is too old for the plugin, and a class path without one
* `stabilityConfigurationPath` and the options for metrics, reports,
  decoys and live literals

It writes no source information and no trace markers, so tools such as a
layout inspector or a system trace do not see the names of composable
functions. It infers no targets either, for which K2 only warns.

With both plugins the serializers get marks too. Those of generic classes
depend on the order of the two `-Xplugin` options, as with K2.

Run `bash compose.sh` from this directory to compile the programs in
`testData/compose` with both compilers and to compare what they print and
all marks. Those in `recomposition.kt` also tell what each change of the
state runs again, and `rules.kt` has the valid and invalid programs of the
plugin's own tests. `tests/compose/refused.txt` lists the valid ones that
the compiler leaves to K2. The script also checks that an earlier output
changes nothing. `bash compose.sh --random 1 200` compares 200 random
programs instead, from the seed 1 on. It needs `runtime-desktop` 1.13.0
in the local Gradle cache, or the version that `COMPOSE` names.

K2 could compile 52 of 86 open-source modules around Compose in a test
with the plugin. 35 of them have composable code, and the compiler accepts
33 of those, and 14 of the other 17.

## Poko

With `-Xplugin` and the jar of the Poko plugin, a class with `@Poko` gets
the `equals`, `hashCode` and `toString` that the plugin gives it. Only the
name `poko-compiler-plugin-0.23.2.jar` counts, as another release can have
other rules. `core/Poko.kt` has the rules, and the code is that of a data
class. The option `pokoAnnotation` names another annotation. The compiler
declines:

* what the plugin reports as an error, such as `@Poko` on a data class
* `@Poko` on a local class or through an alias
* `ReadArrayContent` on what is no array. With Kotlin 2.5.0 the plugin
  fails there
* a superclass from Java with a member such as `equals(Object)`, where the
  plugin fails too
* a class that is serializable, or that delegates an interface with one of
  the three members

Run `bash poko.sh` from this directory to compile the programs in
`testData/poko` with both compilers and to compare what they print. It
also checks that an earlier output changes nothing.
`tests/poko/refused.txt` lists the valid programs that the compiler leaves
to K2. The script needs the plugin and its annotations in the local Gradle
cache, or in `POKO_PLUGIN` and `POKO_CP`.

## Gradle plugin

`gradle-plugin` has a plugin that lets `core` try each Kotlin/JVM
compilation of a build first, and the JVM compilations of a multiplatform
project. K2 compiles what it refuses, as if the
plugin were not there, and reports the errors. Run `bash gradle.sh` from
this directory to build the plugin into the Maven repository
`build/repository` and to test it on the sample in `testData/gradle`.
The test takes about three minutes and downloads what the local Gradle cache
does not have. Kotlin 2.5.0 needs Gradle 8.14 or later. To use the
plugin, add the repository to `pluginManagement` and declare both plugins
in the root project, since they have to share a class loader:

```kotlin
plugins {
    kotlin("jvm") version "2.5.0" apply false
    id("org.jetbrains.kotlin.direct-jvm") version "0.1" apply false
}
```

A multiplatform project has `kotlin("multiplatform")` there instead.

Then apply `org.jetbrains.kotlin.direct-jvm` to every project with the
Kotlin/JVM or the multiplatform plugin. A build ends with a line that counts the accepted
compilations, and `--info` lists why K2 compiled the others. The property
`-Pdirect.jvm=false` turns the plugin off.

The action of the plugin runs before that of K2 and ends the task when the
compiler accepts the module. Nothing is written until then. The plugin
then deletes the incremental caches of K2, so K2 starts anew when it is
the next to compile the module. The compiler runs in a process of its own
for each Gradle daemon, with a heap of 2 GB at most, and ends after 30 idle
minutes. All tasks that Gradle runs at once share it, with one thread for
each module and a second one for a large module while the process has less
to do than processors. So the modules of a build share one warm compiler and
the symbols of their libraries. The process remembers the last modules, up
to 30 million characters of source, and compiles only the files of one that
a change affects. Class files that come out as they were are not
written again. A module that depends on a changed one keeps its classes too
if nothing differs that it looked at. When the compiler refuses a module, its time comes on top of
that of K2.

When Gradle runs on Java 25 or later, a new process starts from an
ahead-of-time archive with the loaded classes and the method profiles of
the compiler. The first process creates it when it has been idle for ten
seconds, or when Gradle ends: a second process compiles the sources of the
compiler three times, which takes 10 to 20 seconds. The archive has 42 MB
and is in `caches/direct-jvm` of the Gradle user home. Its name depends on
the build of Java and on the compiler, and archives that nothing used for
30 days are deleted. The JVM checks the content when it starts. It does
without an archive that is damaged, and the plugin then writes a new one.

A process on a build server ends long before the slower of the two
compilers of the JVM pays off. When the environment has the variable `CI`,
the plugin only lets the JVM use the faster one, and creates no archive.
It uses one that is there, for example from a cache of the build server.

The first compilation of `core` in a new process took 3.5 to 5 seconds
without an archive, 2.1 to 2.7 with one, and 1.4 to 1.6 when `CI` was set
too. A module with one small file took 0.9 seconds without and 0.55 with it.

On a busy workstation with 20 cores the task for `core` itself, 24,600
lines in one module, took 0.7 to 1.3 seconds once the process was warm.
K2 took a minute with a new daemon and then 15 seconds. After an edit to
one file it took 0.5 to 0.7 seconds, and the incremental compilation of K2
0.7 to 1.0.

In warm builds of three open-source projects, one more function in a file
took this long, all compile tasks together. K2 compiled incrementally.

| project | modules compiled | K2 | plugin |
|---|---|---|---|
| clikt | 3 | 1.6 to 1.7 s | 0.21 s |
| mordant | 3 | 2.0 s | 0.17 to 0.21 s |
| http4k | 42 | 1.8 to 2.0 s | 0.9 to 1.1 s |

Gradle itself needs more than that: one to two seconds for each of the
small builds, and six for http4k.

K2 compiles without an attempt:

* with another version of Kotlin than 2.5.0, whose rules the compiler
  follows, or when Gradle runs on Java older than 17
* scripts and the stubs of kapt
* a module with a compiler plugin other than those for serialization,
  Compose and Poko, even one that finds nothing to do there. KSP is none: it generates sources in
  a task before the compilation, and K2 finds no plugin in the file that
  KSP adds to the task
* a module of a project with the atomicfu plugin
* when the task has another action. It can expect to run after the
  compilation, and the end of the task would skip it
* when the Java code of the project has another target, which K2's task
  reports
* with an option that the compiler does not follow, such as `-Werror`,
  `-java-parameters` or `-jvm-default=disable`, with a target older than
  Java 11, or with an older language or API version. "The core compiler"
  lists what it follows

## Local check

From this directory with JDK 25 on PATH run `bash check.sh`. The script
looks for Kotlin 2.5.0 compiler-embeddable, stdlib, reflect, script-runtime, annotations 26.0.2
and kotlinx-coroutines-core-jvm 1.11.0 in the local Gradle cache. To use
an existing compiler classpath, set `KOTLIN_CP` and `KOTLIN_STDLIB` to
absolute paths. It does not download dependencies or change the Gradle build.

Each run builds the older compiler under a fresh `build/check.*` directory,
compiles the same fixtures independently with stock K2 and the direct
worker, compares every output byte, and checks rejection leaves no files.
The target uses JVM 25 and disables parameter, receiver and call assertions.
The experimental companion block and collection literal flags match the
metadata pre-release bit produced by the worker. These checks cover only the included fixtures.

## Extending the older compiler

* Start with a positive Kotlin fixture and a nearby example K2 rejects.
  Capture symbol identity, inferred type and argument mapping in the
  resolver checks before teaching the backend to emit the construct.
* Resolve source type parameters by their declaring tree, node and ordinal
  (`TypeSlot`). Keep type bounds and substitutions in the resolver. A
  method type parameter can shadow one from its class.
* `JvmCompiler.compile` creates a new session per invocation. `Bindings`
  holds the resolved sites for that session. Do not retain source nodes
  in the dependency index or infer a JVM descriptor from a call's result.
* Keep argument order, invocation opcode and default masks in `JvmCall`.
  Both expression emitters use this plan. For fully supplied static calls
  with reordered named arguments, evaluate effects in source order and
  use scoped temporaries from `JvmFrame` to restore JVM order. Reuse
  only stable local reads. Keep two slots for every unboxed long.
* Use `UnsupportedKotlin` for shapes without a verified lowering. Keep
  compiler defects visible. Compare class files and module metadata, then
  compile consumers against each implementation and link each consumer
  with both outputs. A resolver match alone cannot detect an incorrect
  value-class bridge or default method descriptor.

## Whole-module benchmark

Use the same JDK and dependencies as the local check. Supply absolute
paths to a file containing the ordered dependency classpath, an independent
K2 output directory and a directory containing only the module's Kotlin
sources. The classpath must exclude all outputs of the target module.
Choose the same module name, flags and source ordering as the reference.

```bash
bash benchmark.sh /path/to/classpath.txt my_module /path/to/k2-output /path/to/sources > samples.csv
```

Set `DIRECT_SMOKE=1` for one correctness check. For measurements the
worker processes 24 warmup groups (negative rounds) and 12 measured
groups of 16 compilations. Optionally set `CPU` to a Linux logical CPU
on a core with two consecutively numbered siblings. This pins the JVM
and waits before each measured group for one-minute load below 16,
ten-second CPU pressure below 5% and at least 80% idle time on the
other sibling. These thresholds describe the development machine.

Every sample reads fresh sources and publishes a new output directory.
Use only a successful run. Each row is written after comparing all output
bytes and a deterministic in-memory JAR against K2. Add the compilation
and `output_` fields per sample before computing the median. Keep
`jar_` fields separate. CPU and allocated bytes belong to the current
thread. Startup, classpath preparation, comparison and storage durability
are outside the measurement. Set `DIRECT_BUILD_DIR` to an absolute path
with room for 576 published copies. Each run uses a new subdirectory.

## Self check

Run `bash self.sh` from this directory to let `core` compile its own
sources. The result then compiles the same sources again, and both
outputs have to be equal byte for byte. The class files also run under
full verification. It is the largest program in the checks that the
compiler accepts as a whole, so a new source file in `core` can only use
what the compiler supports.

## Target check

Run `bash targets.sh` from this directory to compile for Java 8, 11, 17
and 21 against a library for Java 21. Code that inlines from it has to be
declined for an older target, as K2 rejects it.

## Thread check

Run `bash threads.sh` from this directory to compile the same modules with
one thread and with 3, 8 and 16. Every class has to be equal byte for byte,
and a declined module has to be declined for the same reason. The modules
are `core`, about 2,000 of the accepted upstream tests as one module, and
random small groups of tests, some of which are declined. It takes about a
minute.

## Reuse check

Run `bash reuse.sh` from this directory to change `core` and modules made
of upstream tests step by step. A step adds a statement or an import, adds,
removes, renames, moves or changes a declaration, removes a file, or is one
of the changes of the mutation check. Each version is compiled with what
the one before left and from nothing, which has to give the same bytes or
the same reason to decline. Then it changes class files of a library of
`core`: it removes them, adds ones that the module looked for, or takes
methods or annotations away. At last it makes some files of
`testData/reuse/layers` a library of the others and changes those. The arguments are the number of changes for
each module, 20 by default, and a seed. The output counts how many versions
were compiled in part, and how many kept all classes.

`testData/reuse/cases.txt` has one change for each rule. Files whose names
start with `lib` are a library there, and a case that ends with `(kept)`
must not compile anything, one with `(part)` only some of the files.

## Speed of the core compiler

Run `bash speed.sh` from this directory to compile the sources of `core`
45 times with the core compiler and then with K2, each in one process.
It prints the median and the best speed of the last third of the runs in
non-blank lines per second. Arguments are other files or directories to
compile as one module, `RUNS` sets the number of runs, `THREADS` the number
of threads and `SPEED_CP` the classpath of the sources. The core compiler returns the classes in
memory, where K2 writes them to a directory. Other work on the machine
changes the numbers a lot, so compare two versions side by side.

The goal is 100,000 lines per second. On the development machine, which
had other work to do, 8 threads, which was the default then, compiled
`core`, 23,000 lines in 43 files,
at medians of 91,000 to 93,000 and at best at 116,000. One thread reached
39,000 and at best 44,000. K2 reached 2,800 for an earlier `core` of
17,700 lines. The largest file limits the gain, as one
thread resolves it.

The hardware counters of the processor say where one warm thread loses
its time: about 42% of what it could start goes to waiting for code to
arrive, 16% to wrong guesses of branches and 15% to memory and busy units
together. The compiler runs a lot of different code for each expression,
which does not fit the first cache for instructions. So less code and less
repeated work help here, where a denser layout of the data does not. For
that reason

* `Names` keeps each name as one object, so that equal names compare as
  the same reference and have their hash,
* a `Type` knows whether it mentions variables, parameters or captured
  types, and keeps its descriptor, so that most walks over a type end at
  its root,
* a lookup hands on one level of candidates at a time and leaves out the
  empty ones. A class keeps the names that it `lacks`, since most questions
  about a member have that answer, and a scope keeps the steps of a lookup
  that starts in it,
* `Parser` reads most files in one pass over their characters and one over
  their tokens, and writes the tree directly into the arrays of `Ast`. A
  node comes after its children there, so that the left side of an
  operator needs no place kept in advance,
* `Lists.kt` replaces the functions of the standard library that return a
  list or an empty collection. There each has a class of its own, and a call
  on a list that can be of many classes goes through a search in a table,
* a `KindSet` holds kinds of nodes and tokens as bits,
* a `Library` keeps the class files that it has read,
* `ClassOut` writes the class files and `Frames` computes their frames in
  one loop over the finished code of a method, where the `ClassWriter` of
  ASM follows each instruction as it comes and merges frames later, and
* `CodeFlow` follows the code of a coroutine with numbers in arrays, and
  `StateMachine` writes it to the class file in one pass, where K2 changes
  a list of instructions in many steps. K2's way took more than half of
  the time for a module full of coroutines.

`Parser` leaves a file with a syntax error or a rare form, such as
`$$"text"` or a name with letters outside ASCII, to K2's parser, which
reports the error. Of the files of the surveyed projects 1 in 90 goes
there. See "Parser check".

ASM still reads class files and holds the code of inline functions and
coroutines until it is written. `ClassOut` declines what the compiler never writes. When a jump of a
method is too far for two bytes, it writes the code again with `goto_w`.

`perf stat` with the events `instructions` and `cycles` for the thread
`direct-jvm` compares two versions far better than the time does, once the
compiler has run for a minute or more. It needs
`kernel.perf_event_paranoid` at 1 or below.

## Upstream box tests

Run `bash box.sh` from this directory to compile the upstream box tests
with the direct compiler inside the Kotlin test framework and run them.
`DirectJvmFacade` replaces the four K2 steps of the JVM test pipeline.
The framework still splits files and modules, applies directives and
preprocessors, and its `JvmBoxRunner` verifies the classes and calls
`box()`. Besides the libraries of the local check, the script looks for
kotlin-compiler, kotlin-compiler-internal-test-framework, kotlin-test and
kotlin-stdlib-jdk8 2.5.0, JUnit 5.14.4 and opentest4j 1.3.0 in the local
Gradle cache. Set `BOX_CP` and `BOX_KOTLIN_TEST` to use other paths.

```bash
bash box.sh compiler/testData/codegen/box/enum --only inPackage
```

Arguments are test data paths relative to the checkout, followed by
runner options. Without a path the script runs `box`, `boxJvm`,
`boxModernJdk` and `boxSpec` in `compiler/testData/codegen`, and
`testData/box`, which has tests for defects that no upstream test finds.
Each test ends in one of five states.

* `PASS`: the compiler accepted every module and `box()` returned `OK`.
* `DECLINED`: the compiler or the facade refused a module. The facade
  refuses scripts, a specific JDK and the settings
  that no option of the compiler stands for. The rest of what a test asks
  for reaches the compiler as options, which declines those it does not know.
* `SKIPPED`: the test is not for the JVM, upstream mutes it there, or it
  fails with K2 alone too.
* `DIFFERS`: the test looks at the class files, finds one of the known
  differences and is in `tests/box/differs.txt`.
* `FAIL`: the compiler accepted the test and it then failed verification
  or returned another result, or the compiler threw another exception.

`tests/box/passing.txt` lists the passing tests. The run fails on any
`FAIL`, on a listed test that no longer passes and on a passing test
that is not listed. `--update` adds the unlisted passing tests and never
removes a line. The script prints the path of a report with the state
and reason of every test. `--workers` sets the number of
threads, 4 by default.

The framework is built against the unshaded Kotlin compiler and the
direct compiler against the embeddable one, so `DirectBridge` runs the
compiler in its own class loader. The compiler always compiles against
the running JDK, where the upstream box tests default to a mock JDK. A
test that fails the framework
before the facade runs is skipped: the test data can be newer than the
2.5.0 framework. On a failure `JvmBoxRunner` tries to print the bytecode
as text, which finished class files do not support, so it prints that
exception in place of the listing.

## Header check

Run `bash headers.sh` from this directory to compare what other code can
see of a class. K2 compiles `testData/headers/library`, then K2 and the
direct compiler each compile `testData/headers/user` against it, together
with the small programs in `testData/headers/forms`. Each of those has a
form of code that once was refused, in a package of its own. Flags,
generic signatures, annotations, exceptions, the bytes of the metadata
and the `.kotlin_module` file have to be equal for all that is not
private or synthetic. The name of the module has a character that no
file name can have. Running code seldom notices such a difference, so a
defect of this kind needs a fixture here and not a box test.

## Option check

Run `bash options.sh` from this directory to compare both compilers under
options. It makes the comparison of the header check for the sources in
`testData/options` and runs what they compile to. The files in
`testData/options/rules` have small programs under the options in the
first line, and each says whether both compilers have to accept it. The
direct compiler has to accept a refused one without the options.

## Upstream consumer check

Run `bash consumer.sh` from this directory to test that K2 can use the
output as a library. The direct compiler compiles all modules of a test
but the one with `box()`, and K2 compiles that one against the result.
The check runs the tests in `codegen/box`, `codegen/boxInline` and
`testData/box` that have two or more modules or files. As in the
upstream inline tests, the files of a single module are first split into
a library and its user.

The states, the options and the list work as for `box.sh`. The list is
`tests/box/consumer.txt`. A test that fails also when K2 compiles every
module counts as `SKIPPED`, because K2 or the framework is then the
cause.

`bash user.sh` is the same check the other way around: K2 compiles the
libraries and the direct compiler the module with `box()`. It finds what
the direct compiler gets wrong about class files that it did not write
itself, above all when it copies the code of an inline function. It also
runs the tests in `testData/box`. Its lists are `tests/box/user.txt` and
`tests/box/user-differs.txt`.

K2 copies the bytecode of an inline function, not a call, so such code
follows these rules of the K2 inliner:

* `f$default` holds the whole body of `f`.
* A lambda or a functional interface wrapper in the body is a public
  class, and `needClassReification` comes before one that uses a reified
  parameter.
* Markers stand around each copy of a `finally` block, and no dead code
  separates the block from the range it belongs to.
* Private members are used through public `access$` methods.
* A value that meets another, in a variable, a result or a branch, is cast
  to the type they share even if it is a subtype. The inliner computes the
  frames anew and takes the common class of two others for `Object`.
* A lambda does not check its parameters for null if the inline function
  can copy it, which includes a `crossinline` one. One for a `noinline`
  parameter does.
* `f$$forInline` holds the body of a suspend function `f` before it
  became a state machine. The suspend members of a class or lambda have
  such a copy too if the class captures an inline parameter. The copy in
  a class first names the class that keeps its state.

In code that the direct compiler expands itself, a value of a reified type
stays an object of any class until its user needs more, as in the code of
K2. An unchecked cast can have put an `Integer` where the call says `Float`.

## Upstream soundness check

Run `bash soundness.sh` from this directory to test the rule in "Role":
the compiler must refuse every program that K2 rejects. The script gives
each upstream diagnostics test to the compiler, and each file in
`testData/soundness`. Those are small programs K2 rejects, with its error
in the first line. Add one for every new rule. When the compiler accepts
a module, the stock K2 compiler gets the same sources and classpath
with its default settings. Its answer is kept in
`build/k2-verdicts` under a hash of everything it depends on. The script
needs the same libraries as `box.sh`, and the scripts share `harness.sh`.

```bash
bash soundness.sh compiler/testData/diagnostics/tests/overload
```

Without a path the script runs `compiler/testData/diagnostics/tests`,
`testsWithStdLib` and `testData/soundness`. Each test ends in one of five states.

* `UNSOUND`: the compiler accepted a module that K2 rejects.
* `CRASH`: the compiler failed with an exception that is not a refusal.
* `ACCEPTED`: the compiler accepted a module and K2 compiles it too.
* `DECLINED`: the compiler or the facade refused every module.
* `SKIPPED`: the test is not for the JVM, or it fails the framework
  before the facade runs.

`tests/soundness/known-defects.txt` lists the tests known to be `UNSOUND`
or `CRASH`. The run fails on an unlisted one and on a listed test that
is no longer a defect. `--update` removes those repaired tests. A line
is added only by hand.

K2 is the judge, not the markers in the test data. A marker can stand
for a warning, and the test data can expect a language version that the
2.5.0 compiler does not have. Files such as `name.ll.kt` and
`name.reversed.kt` hold other expectations for `name.kt` and are left
out. A test module that others depend on is compiled with K2 first, as
long as it depends on nothing itself and has no Java files. The upstream
diagnostics tests resolve it from source instead, so K2 judges here with
the same class files the compiler got.
The check says nothing about a module the compiler declines, so its
weight grows with the number of `ACCEPTED` tests.

## Isolation check

A module of the soundness check is declined as soon as one of its errors
is found, so a declined test with ten errors says nothing about nine of
them. Run `bash isolate.sh` from this directory to test each marked
error on its own. The check leaves out the statements and declarations
with the other errors, and the top level declarations that the compiler
refuses without an error. K2 judges what the compiler still accepts.

```bash
bash isolate.sh compiler/testData/diagnostics/tests/smartCasts
```

Without a path the script takes all diagnostics tests. `WORKERS` sets
the number of threads, 4 by default. The run fails when it finds a
program that K2 rejects or that crashes the compiler. The report names
the error, the test and the line, and a directory beside it holds the
programs. An error is proved when the compiler accepts the test without
it and declines the test with it. The lines that start with `UNPROVED`
name the kinds of errors in the lists of K2 that no test proves, with
the number of places that have one.

## Mutation check

The upstream tests say little about programs that are almost valid. Run
`bash mutate.sh` from this directory to change one place in each program
that the compiler accepts, such as a modifier, a type, a name or a line.
K2 judges every changed program that the compiler still accepts, and the
JVM verifies the classes of those that K2 accepts too.

```bash
bash mutate.sh 12 5 compiler/testData/codegen/box/when
```

The arguments are the number of changes for each program, a seed and test
data paths. The same arguments give the same changes, so take a new seed
to look for more. Without a path the script takes the passing box tests
and the diagnostics tests. `WORKERS` sets the number of threads, 4 by
default. The run fails when it finds a program that K2 rejects, that
crashes the compiler or that has a class the JVM refuses. The report
names the error, the test and the line before and after the change.
Reduce each find to a small program in `testData/soundness`, or in
`testData/box` if the program is valid.

## Table check

A random change rarely meets a rule that concerns one modifier in one
place. Run `bash tables.sh` from this directory to compile every
combination of a few choices instead: each modifier and annotation on
each declaration in each place, forms of properties, functions and
classes, operators on operands of all types, values where another type
is asked for, the ways a block can end, and things of one name in the
scopes around a place. K2 judges the programs that the compiler accepts,
and the JVM verifies their classes.

```bash
bash tables.sh modifiers classes
```

The arguments are the names of tables, which `tests/mutation/Tables.kt`
lists. Without a name the script takes all of them, about 420,000
programs. `WORKERS` sets the number of threads, 4 by default. The run
fails when it finds a program that K2 rejects, that crashes the compiler
or that has a class the JVM refuses. A rule of the language that depends
on a few choices belongs in a table, so that no combination is missed.

## Parser check

Run `bash parser.sh` from this directory to read programs with `Parser`
and with K2's parser and to compare the trees node by node. The run fails
when `Parser` reads what K2 refuses, reads anything differently, or leaves
too many files to K2. It takes

* the small programs in `testData/parser/forms.txt` with every word and
  sign of the language in place of every piece of them and between every
  two pieces, and with random changes, 1.5 million texts in all,
* the test data of the repository and the sources of `core`, and
* random changes to these files for a minute. Most are small, since a text
  that is nearly valid finds the most.

```bash
bash parser.sh 300 7 ~/project/src
```

The arguments are the seconds for the last part, a seed, and other files
or directories to read. A failing text is written to the build directory.
The grammar is that of Kotlin 2.5.0, not that of this checkout, which is
newer. A new form belongs in `Parser` when it is common enough to matter
for speed, and in `forms.txt` with it. Until then it has to end in
`fail()` there.

## Upstream comparison

Run `bash audit.sh` from this directory to check the current checkout's
single-file JVM box sources against K2 using the standard library only.
The audit excludes files without a box entry point and those with module,
file, language, API version, backend selection or JVM target directives.
It reports exact outputs, mismatches and declines at each stage. It never
runs the test programs. The upstream test runner remains necessary for
runtime behavior and directives.

A failure to compile an accepted file with K2, a changed file set, or any
byte difference fails the audit. It also checks that the original two
matches remain admitted. The syntax count includes raw files containing
test markup. A separate count identifies inline class placeholders and
diagnostic markers normally rewritten by the upstream runner. The audit
only compares admitted inputs and cannot by itself qualify a compiler
for builds.
