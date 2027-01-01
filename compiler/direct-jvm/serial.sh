#!/usr/bin/env bash
# Compile programs that use the serialization plugin with both compilers and compare what they do.
# Arguments are programs, by default all in testData/serialization. SERIALIZATION names the version of the library, TARGET that of the JVM.
set -euo pipefail
programs=()
for program in "$@"; do programs+=("$(realpath "$program")"); done
source "$(dirname "$0")/build.sh"
cache=${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1
cached() {
    local name=${1%/*}
    local jar=("$cache/$1"/*/"${name##*/}-${1##*/}.jar")
    [[ -f ${jar[0]} ]] || { echo "Missing $1. Set SERIALIZATION_PLUGIN and SERIALIZATION_CP." >&2; exit 1; }
    printf '%s' "${jar[0]}"
}
version=${SERIALIZATION:-1.11.0}
plugin=${SERIALIZATION_PLUGIN:-$(cached org.jetbrains.kotlin/kotlin-serialization-compiler-plugin-embeddable/2.5.0)}
library=${SERIALIZATION_CP:-$(cached org.jetbrains.kotlinx/kotlinx-serialization-core-jvm/$version):$(cached org.jetbrains.kotlinx/kotlinx-serialization-json-jvm/$version)}
[[ ${#programs[@]} -gt 0 ]] || programs=("$root"/testData/serialization/*.kt)
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Plugins.kt" -d programs.jar & tool=$!
"${compiler[@]}" -Werror -classpath "$stdlib:$library" "$root/testData/serialization/support/Support.kt" -d support.jar
wait $tool
java "${access[@]}" -Xmx4g -Dkotlin.environment.keepalive=true -Dkind=serialization -Dplugins="$plugin" -Dtarget="${TARGET:-25}" -Dlibraries="$out/support.jar:$stdlib:$library" \
    -cp "programs.jar:core.jar:frontend.jar:$KOTLIN_CP" PluginsKt programs "$root/tests/serialization/refused.txt" "${programs[@]}"
