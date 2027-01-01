#!/usr/bin/env bash
# Compile programs with the Compose plugin with both compilers and compare what they do, what they recompose and how the classes are marked.
# Arguments are programs, by default all in testData/compose, or `--random`, a seed and a number for that many random ones. COMPOSE names the version of the library, TARGET that of the JVM.
set -euo pipefail
programs=()
random=()
if [[ ${1:-} == --random ]]; then random=("${2:?a seed}" "${3:?a number of programs}"); shift 3; fi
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
if [[ ${#random[@]} -gt 0 ]]; then
    python3 "$root/tests/compose/programs.py" "${random[@]}" > random.kt
    programs+=("$PWD/random.kt")
fi
[[ ${#programs[@]} -gt 0 ]] || programs=("$root"/testData/compose/*.kt)
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Plugins.kt" -d programs.jar & tool=$!
"${compiler[@]}" -Werror -Xfriend-paths=core.jar -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root"/tests/mutation/{Reuse,Libraries,Halves,Mutation}.kt -d reuse.jar & edits=$!
"${compiler[@]}" -Werror -Xplugin="$plugin" -classpath "$stdlib:$coroutines:$library" "$root"/testData/compose/support/*.kt -d support.jar
wait $tool; wait $edits

plugins() {
    java "${access[@]}" -Xmx3g -Dkotlin.environment.keepalive=true -Dkind="$1" -Dplugins="$2" -Dtarget="${TARGET:-25}" -Dlibraries="$3" \
        -cp "programs.jar:core.jar:frontend.jar:$KOTLIN_CP" PluginsKt "$4" "$root/tests/compose/refused.txt" "${@:5}"
}

# What an earlier version left does not change the marks.
reuse() {
    cd "$root/../.."
    java "${access[@]}" -Xss16m -Xmx4g -Doptions="-Xplugin=$plugin" -cp "$out/reuse.jar:$out/core.jar:$out/frontend.jar:$KOTLIN_CP" ReuseKt \
        "$KOTLIN_CP:$out/frontend.jar:$library" 10 1 "$root/core" "$root/tests/box/passing.txt" "$root/testData/compose/reuse.txt" "$root/testData/reuse/layers"
    echo "PASS reuse with marks"
}

# The plugins see the code of each other, in the order in which they come.
serializing=$(cached org.jetbrains.kotlin/kotlin-serialization-compiler-plugin-embeddable/2.5.0)
serialization=$(cached org.jetbrains.kotlinx/kotlinx-serialization-core-jvm/1.11.0):$(cached org.jetbrains.kotlinx/kotlinx-serialization-json-jvm/1.11.0)
both="$stdlib:$coroutines:$library:$serialization"
parts=()
plugins compose "$plugin" "$out/support.jar:$stdlib:$coroutines:$library" programs "${programs[@]}" > programs.log 2>&1 & parts+=($!)
plugins "both plugins" "$plugin:$serializing" "$both" both "$root"/testData/compose/serialization/*.kt > both.log 2>&1 & parts+=($!)
plugins "both plugins, the other first" "$serializing:$plugin" "$both" other "$root"/testData/compose/serialization/*.kt > other.log 2>&1 & parts+=($!)
reuse > reuse.log 2>&1 & parts+=($!)
failed=0
for part in "${parts[@]}"; do wait "$part" || failed=1; done
cat programs.log both.log other.log reuse.log
exit $failed
