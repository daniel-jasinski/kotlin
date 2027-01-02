#!/usr/bin/env bash
# Compile programs that use the Poko plugin with both compilers and compare what they do.
# Arguments are programs, by default all in testData/poko. TARGET names the version of the JVM.
set -euo pipefail
programs=()
for program in "$@"; do programs+=("$(realpath "$program")"); done
source "$(dirname "$0")/build.sh"
cache=${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1
cached() {
    local jar=("$cache/dev.drewhamilton.poko/$1/0.23.2"/*/"$1-0.23.2.jar")
    [[ -f ${jar[0]} ]] || { echo "Missing $1 0.23.2. Set POKO_PLUGIN and POKO_CP." >&2; exit 1; }
    printf '%s' "${jar[0]}"
}
plugin=${POKO_PLUGIN:-$(cached poko-compiler-plugin)}
library=${POKO_CP:-$(cached poko-annotations-jvm)}
[[ ${#programs[@]} -gt 0 ]] || programs=("$root"/testData/poko/*.kt)
"${compiler[@]}" -Werror -Xfriend-paths=core.jar -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root"/tests/mutation/{Reuse,Libraries,Halves,Mutation}.kt -d reuse.jar & edits=$!
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Plugins.kt" -d programs.jar
wait $edits
java "${access[@]}" -Xmx4g -Dkotlin.environment.keepalive=true -Dkind=poko -Dplugins="$plugin" -Dtarget="${TARGET:-25}" -Dlibraries="$stdlib:$library" \
    -cp "programs.jar:core.jar:frontend.jar:$KOTLIN_CP" PluginsKt programs "$root/tests/poko/refused.txt" "${programs[@]}"
cd "$root/../.."
java "${access[@]}" -Xss16m -Xmx4g -Doptions="-Xplugin=$plugin" -cp "$out/reuse.jar:$out/core.jar:$out/frontend.jar:$KOTLIN_CP" ReuseKt \
    "$KOTLIN_CP:$out/frontend.jar:$library" 10 1 "$root/core" "$root/tests/box/passing.txt" "$root/testData/poko/reuse.txt" "$root/testData/reuse/layers"
echo "PASS reuse with Poko"
