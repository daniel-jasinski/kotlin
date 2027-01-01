#!/usr/bin/env bash
# Build the Gradle plugin into a Maven repository, then compile a sample with it.
# GRADLE is the Gradle to run. The arguments go to it.
set -euo pipefail
source "$(dirname "$0")/build.sh"
cache=${GRADLE_USER_HOME:-$HOME/.gradle}
gradle=${GRADLE:-$(ls -d "$cache"/wrapper/dists/gradle-9*/*/gradle-*/bin/gradle | sort -V | tail -1)}
module() { find "$cache/caches/modules-2/files-2.1/org.jetbrains.kotlin/$1/2.5.0" -name "$1-2.5.0*.jar" ! -name '*-sources.jar' | sort | tail -1; }
kotlinPlugin=$(module kotlin-gradle-plugin)
"${release[@]}" -Werror -Xwarning-level=DEPRECATION:disabled -opt-in=org.jetbrains.kotlin.gradle.InternalKotlinGradlePluginApi \
    -Xfriend-paths="$kotlinPlugin" \
    -classpath "$stdlib:frontend.jar:core.jar:$kotlinPlugin:$(module kotlin-gradle-plugin-api):$(ls "$(dirname "$gradle")"/../lib/*.jar | paste -sd:)" \
    "$root"/gradle-plugin/*.kt -d plugin.jar

# One jar has the plugin and the compiler.
id=org.jetbrains.kotlin.direct-jvm
version=0.1
mkdir -p classes/META-INF/gradle-plugins
for jar in frontend core plugin; do (cd classes && jar xf "../$jar.jar" && rm META-INF/MANIFEST.MF); done
# Training for the archive of its classes.
mkdir -p classes/training
cp "$root"/core/*.kt classes/training
echo "implementation-class=org.jetbrains.kotlin.direct.gradle.DirectJvmPlugin" > "classes/META-INF/gradle-plugins/$id.properties"
publish() {
    local directory=$build/repository/${1//.//}/$2/$version
    mkdir -p "$directory"
    echo "<project><modelVersion>4.0.0</modelVersion><groupId>$1</groupId><artifactId>$2</artifactId><version>$version</version>$3</project>" > "$directory/$2-$version.pom"
    [[ -z ${4:-} ]] || mv "$4" "$directory/$2-$version.jar"
}
jar cf all.jar -C classes .
publish org.jetbrains.kotlin direct-jvm-gradle-plugin "" all.jar
publish "$id" "$id.gradle.plugin" "<packaging>pom</packaging><dependencies><dependency><groupId>org.jetbrains.kotlin</groupId><artifactId>direct-jvm-gradle-plugin</artifactId><version>$version</version></dependency></dependencies>"
echo "The plugin is in $build/repository"

cp -r "$root/testData/gradle" sample
cd sample
jdks=$(ls -d "$cache"/jdks/*/ | paste -sd,)
# Runs Gradle and expects it to succeed, or to fail after "not". The rest of the lines are patterns its output has to match.
build() {
    local expected=0 patterns=() status=0
    [[ $1 != not ]] || { expected=1; shift; }
    local name=$1; shift
    while [[ $1 != -- ]]; do patterns+=("$1"); shift; done
    shift
    GRADLE_USER_HOME=$out/home GRADLE_RO_DEP_CACHE=$cache/caches "$gradle" --no-scan --console=plain --info --configuration-cache --build-cache \
        -Pdirect.repository="$build/repository" -Porg.gradle.java.installations.paths="$jdks" -Dorg.gradle.jvmargs=-Xmx1g -Dkotlin.daemon.jvmargs=-Xmx1g \
        "${arguments[@]}" "$@" :app:run :lib:runTests :shared:runTests :refused:classes :design:runTests > "../$name.log" 2>&1 || status=1
    [[ $status == "$expected" ]] || { echo "FAIL $name: Gradle ended with $status, see $out/$name.log"; exit 1; }
    for pattern in "${patterns[@]}"; do
        grep -qE -- "$pattern" "../$name.log" || { echo "FAIL $name: no $pattern in $out/$name.log"; exit 1; }
    done
    echo "PASS $name"
}
arguments=("$@")
unset CI
trap 'GRADLE_USER_HOME=$out/home "$gradle" --stop > /dev/null' EXIT
main=app/src/main/kotlin/Main.kt
library=lib/src/main/kotlin/Library.kt
edit() { sed "$1" "$2" > edited; mv edited "$2"; }

build first '^Direct JVM compiler: 6 of 8 ' '^K2 compiled :design:compileTestKotlin: composable code' '^stable: 0, changing: 8$' '^K2 compiled :refused:compileKotlin: other actions' '^after the compilation' '^Hello, world' '^0!1!2!$' '^12$' '^tests pass' '^JVM: JVM 5$' --
build unchanged '^Reusing configuration cache' '^> Task :lib:compileKotlin UP-TO-DATE' '^> Task :app:compileKotlin UP-TO-DATE' --
cp -r lib/build/classes/kotlin/main before

# The module that inlines the function has to follow.
edit 's/append(action(i))/append(action(i + 1))/' $library
touch ../earlier
build inline '^Direct JVM compiler: 3 of 3 ' '^1!2!3!$' --
# Gradle has nothing to do for classes that stay as they are.
[[ $(find lib/build/classes/kotlin/main -type f -newer ../earlier) == lib/build/classes/kotlin/main/sample/LibraryKt.class ]] || { echo "FAIL classes written again"; exit 1; }

# K2 reports what is wrong, and nothing of ours is in the way.
edit 's/fun area(shape: Shape): Int/fun area(shape: Shape): String/' $main
build not error '^e: .*Main.kt:[0-9]' '^K2 compiled :app:compileKotlin: ' --
edit 's/fun area(shape: Shape): String/fun area(shape: Shape): Int/' $main
build corrected '^Direct JVM compiler: 1 of 1 |^> Task :app:compileKotlin (FROM-CACHE|UP-TO-DATE)' '^12$' --

# K2 takes over a module with a construct that the compiler refuses, then compiles changes to it, then gives it back.
echo 'package sample

class Extra' > lib/src/main/kotlin/Extra.kt
build added '^Direct JVM compiler: ' --
test -f lib/build/classes/kotlin/main/sample/Extra.class
cp $library kept
echo '@Target(AnnotationTarget.TYPE_PARAMETER) annotation class Mark
class Marked<@Mark T>' >> $library
build refused '^K2 compiled :lib:compileKotlin: type parameter annotation' '^1!2!3!$' '^tests pass' --
test -f lib/build/classes/kotlin/main/sample/Extra.class
rm lib/src/main/kotlin/Extra.kt
edit 's/append(action(i + 1))/append(action(i + 2))/' $library
build incremental '^K2 compiled :lib:compileKotlin: type parameter annotation' '^2!3!4!$' --
test ! -e lib/build/classes/kotlin/main/sample/Extra.class
sed 's/append(action(i + 1))/append(action(i))/' kept > $library
build returned '^> Task :lib:compileKotlin' '^0!1!2!$' --
test ! -e lib/build/classes/kotlin/main/sample/Marked.class
diff -r before lib/build/classes/kotlin/main

# The compiler sees the JDK of the module, not the one that Gradle runs on.
echo 'fun newer() = Thread.ofVirtual()' >> $main
build not jdk '^e: .*ofVirtual' '^K2 compiled :app:compileKotlin: ' --
edit '$d' $main

# A process that ended is replaced. The first one leaves an archive, and the next ones start from it.
process() { pgrep -P "$(cat ../home/daemon/*/daemon-*.out.log 2>/dev/null | grep -o 'pid=[0-9]*' | tail -1 | cut -d= -f2)" -f -- "$1.*CompilerServerKt"; }
if [[ $(java -version 2>&1) == *'"25'* ]]; then
    for _ in $(seq 60); do ! compgen -G "../home/caches/direct-jvm/*.archive" > /dev/null || break; sleep 1; done
    [[ $(find ../home/caches/direct-jvm -type f | wc -l) == 1 ]] || { echo "FAIL archive"; exit 1; }
    archived=-XX:AOTCache=
fi
kill "$(process '')"
edit 's/append(action(i))/append(action(i + 3))/' $library
build restarted '^Direct JVM compiler: 3 of 3 ' '^3!4!5!$' --
process "${archived:-}" > /dev/null || { echo "FAIL the process does not use the archive"; exit 1; }

# A build server gets a process for a short life. A damaged archive is not used, and another one takes its place.
kill "$(process '')"
edit 's/append(action(i + 3))/append(action(i + 2))/' $library
# Gradle compiles all of it again then.
CI=true build server '^Direct JVM compiler: 6 of 8 ' '^2!3!4!$' --
process -XX:TieredStopAtLevel=1 > /dev/null || { echo "FAIL the process on a build server"; exit 1; }
if [[ -n ${archived:-} ]]; then
    kill "$(process '')"
    python3 -c 'import sys; f = open(sys.argv[1], "r+b"); f.seek(4 << 20); f.write(b"\xff" * (8 << 20))' ../home/caches/direct-jvm/*.archive
    cp ../home/caches/direct-jvm/*.archive ../broken.archive
    # Not one that the build cache has.
    edit 's/append(action(i + 2))/append(action(i + 9))/' $library
    build broken '^Direct JVM compiler: [36] of [38] ' '^9!10!11!$' --
    for _ in $(seq 60); do cmp -s ../home/caches/direct-jvm/*.archive ../broken.archive || break; sleep 1; done
    ! cmp -s ../home/caches/direct-jvm/*.archive ../broken.archive || { echo "FAIL the broken archive is still there"; exit 1; }
fi

edit 's/append(action(i + [29]))/append(action(i + 3))/' $library
build cached '^> Task :lib:compileKotlin FROM-CACHE' '^> Task :app:compileKotlin FROM-CACHE' '^3!4!5!$' -- clean

# K2's task checks this before it compiles.
echo 'extensions.configure<JavaPluginExtension> { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }' >> lib/build.gradle.kts
edit 's/append(action(i + 3))/append(action(i + 4))/' $library
build not target 'Inconsistent JVM[- ][Tt]arget' '^K2 compiled :lib:compileKotlin: different target of the Java code' --
edit '$d' lib/build.gradle.kts

# The compiler follows common options, and what they ask for sends a module to K2 like any other error.
echo 'extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> {
    compilerOptions {
        progressiveMode = true
        jvmDefault = org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode.NO_COMPATIBILITY
        freeCompilerArgs.addAll("-Xjdk-release=17", "-Xconsistent-data-class-copy-visibility", "-Xexpect-actual-classes")
    }
}' >> lib/build.gradle.kts
echo '
interface Bodies { fun body() = 1 }' >> $library
build options '^Direct JVM compiler: 3 of 3 ' '^4!5!6!$' '^tests pass' --
test -e lib/build/classes/kotlin/main/sample/Bodies.class -a ! -e 'lib/build/classes/kotlin/main/sample/Bodies$DefaultImpls.class'
echo 'extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension> { explicitApi() }' >> lib/build.gradle.kts
build not explicit '^e: .*Library.kt:[0-9]' '^K2 compiled :lib:compileKotlin: public declaration without a visibility' --
edit '$d' lib/build.gradle.kts

# KSP puts a file without a plugin on the class path for plugins. K2 finds a plugin only by a service.
mkdir -p services/META-INF/services
jar cf lib/nothing.jar -C ../classes META-INF/gradle-plugins
echo '# none' > services/META-INF/services/org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
jar cf lib/plugin.jar -C services META-INF
echo 'dependencies { "kotlinCompilerPluginClasspath"(files("nothing.jar")) }' >> lib/build.gradle.kts
build nothing '^Direct JVM compiler: 2 of 2 ' '^tests pass' --
edit 's/nothing.jar/plugin.jar/' lib/build.gradle.kts
build plugin '^K2 compiled :lib:compileKotlin: compiler plugin plugin.jar' '^tests pass' --
edit '$d' lib/build.gradle.kts

build disabled '^4!5!6!$' -- -Pdirect.jvm=false
! grep -q "Direct JVM" ../disabled.log
echo "PASS all builds of the sample"
