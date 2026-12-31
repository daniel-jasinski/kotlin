#!/usr/bin/env bash
# Standalone to keep the experiment independent of the bootstrapped compiler.
set -euo pipefail
root=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
cd "$root"
if [[ -z ${KOTLIN_CP:-} ]]; then
    cache=${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1
    for dependency in org.jetbrains.kotlin/kotlin-compiler-embeddable/2.5.0 \
        org.jetbrains.kotlin/kotlin-stdlib/2.5.0 org.jetbrains.kotlin/kotlin-reflect/2.5.0 \
        org.jetbrains.kotlin/kotlin-script-runtime/2.5.0 org.jetbrains/annotations/26.0.2 \
        org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.11.0; do
        name=${dependency%/*}
        jar=("$cache/$dependency"/*/"${name##*/}-${dependency##*/}.jar")
        [[ -f ${jar[0]} ]] || { echo "Missing $dependency. Set KOTLIN_CP." >&2; exit 1; }
        KOTLIN_CP="${KOTLIN_CP:+$KOTLIN_CP:}${jar[0]}"
    done
fi
stdlib=${KOTLIN_STDLIB:-$(tr : '\n' <<< "$KOTLIN_CP" | awk '/\/kotlin-stdlib-2[.]5[.]0.jar$/{print;exit}')}
test -f "$stdlib"
build=${DIRECT_BUILD_DIR:-$root/build}
mkdir -p "$build"
out=$(mktemp -d "$build/check.XXXXXXXX")
cd "$out"
access=(--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow)
vm=(java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx2g "${access[@]}")
compiler=("${vm[@]}" -cp "$KOTLIN_CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 25)
# Gradle runs on Java 17 and later, and its plugin starts the compiler there.
# Nothing but Kotlin calls into these parts. Checks for null at every call only make their code larger.
release=("${compiler[@]}" -jvm-target 17 -Xjdk-release=17 -Xno-param-assertions -Xno-call-assertions -Xno-receiver-assertions)
"${release[@]}" -Werror -classpath "$KOTLIN_CP" "$root"/src/*.kt -d frontend.jar
# The parts that need only the front end compile side by side.
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:frontend.jar" "$root"/backend/*.kt -d backend.jar & backend=$!
"${release[@]}" -Werror -classpath "$KOTLIN_CP:frontend.jar" "$root"/core/*.kt -d core.jar & core=$!
wait $backend
wait $core
stockFlags=(-Xcompanion-blocks-and-extensions -Xcollection-literals -jvm-default=no-compatibility -Xlambdas=indy -Xno-param-assertions -Xno-receiver-assertions -Xno-call-assertions)
