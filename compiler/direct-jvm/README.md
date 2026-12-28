# Direct Kotlin/JVM experiment

This is a standalone research compiler for a subset of Kotlin/JVM. Keep
the standard Kotlin compiler for builds. The experiment has no fallback
and can reject valid programs or accept invalid ones. It does not implement
general compiler plugins, diagnostics or incremental compilation.

The front end in `src` builds an index over an immutable classpath and resolves
fresh sources on one worker. The JVM backend in `backend` writes classes
and metadata with ASM. The worker publishes the complete directory in one
atomic move. The output path must be unused and exclusively owned.
The experiment reuses Kotlin's parser, metadata utilities and shaded ASM.
It does not run FIR or load reference output during direct compilation.

## Local check

From this directory with JDK 25 on PATH run `bash check.sh`. The script
looks for Kotlin 2.5.0 compiler-embeddable, stdlib, reflect, script-runtime, annotations 26.0.2
and kotlinx-coroutines-core-jvm 1.11.0 in the local Gradle cache. To use
an existing compiler classpath, set `KOTLIN_CP` and `KOTLIN_STDLIB` to
absolute paths. It does not download dependencies or change the Gradle build.

Each run builds both halves under a fresh `build/check.*` directory,
compiles the same fixtures independently with stock K2 and the direct
worker, compares every output byte, and checks rejection leaves no files.
The target uses JVM 25 and disables parameter, receiver and call assertions.
The experimental companion block and collection literal flags match the
metadata pre-release bit produced by the worker. These checks cover only the included fixtures.

## Extending the compiler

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
