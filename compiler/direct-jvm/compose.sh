#!/usr/bin/env bash
# Compile programs with the Compose plugin with both compilers and compare what they do and how the classes are marked.
# Arguments are programs, by default all in testData/compose. COMPOSE names the version of the library, TARGET that of the JVM.
set -euo pipefail
programs=()
for program in "$@"; do programs+=("$(realpath "$program")"); done
source "$(dirname "$0")/build.sh"
cache=${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1
cached() {
    local name=${1%/*}
    local jar=("$cache/$1"/*/"${name##*/}-${1##*/}.jar")
    [[ -f ${jar[0]} ]] || { echo "Missing $1 in the Gradle cache." >&2; exit 1; }
    printf '%s' "${jar[0]}"
}
version=${COMPOSE:-1.13.0}
plugin=${COMPOSE_PLUGIN:-$(cached org.jetbrains.kotlin/kotlin-compose-compiler-plugin-embeddable/2.5.0)}
library=${COMPOSE_CP:-$(cached androidx.compose.runtime/runtime-desktop/$version):$(cached androidx.compose.runtime/runtime-annotation-jvm/$version):$(cached androidx.collection/collection-jvm/1.5.0)}
coroutines=$(tr : '\n' <<< "$KOTLIN_CP" | awk '/\/kotlinx-coroutines-core-jvm-/{print;exit}')
[[ ${#programs[@]} -gt 0 ]] || programs=("$root"/testData/compose/*.kt)
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Plugins.kt" -d programs.jar & tool=$!
"${compiler[@]}" -Werror -Xplugin="$plugin" -classpath "$stdlib:$library" "$root/testData/compose/support/Support.kt" -d support.jar
wait $tool
java "${access[@]}" -Xmx4g -Dkotlin.environment.keepalive=true -Dkind=compose -Dplugins="$plugin" -Dtarget="${TARGET:-25}" -Dlibraries="$out/support.jar:$stdlib:$coroutines:$library" \
    -cp "programs.jar:core.jar:frontend.jar:$KOTLIN_CP" PluginsKt programs "$root/tests/compose/refused.txt" "${programs[@]}"

# The plugins see the code of each other, in the order in which they come.
serializing=$(cached org.jetbrains.kotlin/kotlin-serialization-compiler-plugin-embeddable/2.5.0)
serialization=$(cached org.jetbrains.kotlinx/kotlinx-serialization-core-jvm/1.11.0):$(cached org.jetbrains.kotlinx/kotlinx-serialization-json-jvm/1.11.0)
for both in "$plugin:$serializing" "$serializing:$plugin"; do
    java "${access[@]}" -Xmx4g -Dkotlin.environment.keepalive=true -Dkind="both plugins" -Dplugins="$both" -Dtarget="${TARGET:-25}" -Dlibraries="$stdlib:$coroutines:$library:$serialization" \
        -cp "programs.jar:core.jar:frontend.jar:$KOTLIN_CP" PluginsKt both "$root/tests/compose/refused.txt" "$root"/testData/compose/serialization/*.kt
done

# What an earlier version left does not change the marks.
"${compiler[@]}" -Werror -Xfriend-paths=core.jar -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root"/tests/mutation/{Reuse,Libraries,Halves,Mutation}.kt -d reuse.jar
cd "$root/../.."
java "${access[@]}" -Xss16m -Xmx4g -Doptions="-Xplugin=$plugin" -cp "$out/reuse.jar:$out/core.jar:$out/frontend.jar:$KOTLIN_CP" ReuseKt \
    "$KOTLIN_CP:$out/frontend.jar:$library" 10 1 "$root/core" "$root/tests/box/passing.txt" "$root/testData/compose/reuse.txt" "$root/testData/reuse/layers"
echo "PASS reuse with marks"
