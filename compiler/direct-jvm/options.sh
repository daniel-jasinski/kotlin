#!/usr/bin/env bash
# Compile under options of K2 with both compilers. Compare what they accept and what other code can see of the classes.
set -euo pipefail
source "$(dirname "$0")/build.sh"
data="$root/testData/options"
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root"/tests/{Self,Headers,OptionRules}.kt -d tools.jar & tools=$!
"${compiler[@]}" -nowarn -jvm-default=disable -classpath "$KOTLIN_CP" "$data"/library/*.kt -d library
javac -d library $(find "$data/library" -name '*.java')
wait $tools
libraries="$KOTLIN_CP:$out/library"
direct=("${vm[@]}" -Xss8m -cp "tools.jar:core.jar:frontend.jar:$KOTLIN_CP")

# Arguments: a directory with sources, a name for the result and the options.
compare() {
    local source=$1 name=$2; shift 2
    "${compiler[@]}" -nowarn "$@" -classpath "$libraries" "$data/$source"/*.kt -d "$name-k2" & local stock=$!
    "${direct[@]}" ${*:+-Doptions="$*"} SelfKt "$libraries" "$name-direct" "$data/$source"/*.kt
    wait $stock
    "${vm[@]}" -cp "tools.jar:$KOTLIN_CP" HeadersKt "$name-k2" "$name-direct"
}
# Both have to print the same.
runs() {
    local kind
    for kind in k2 direct; do "${vm[@]}" -Xverify:all -cp "$1-$kind:$libraries" "$2" > "$1-$kind.txt"; done
    diff "$1-k2.txt" "$1-direct.txt"
}
parts=()
(compare defaults defaults -jvm-default=no-compatibility && runs defaults DefaultsKt) > defaults.log 2>&1 & parts+=($!)
(compare compatible compatible && runs compatible CompatibleKt) > compatible.log 2>&1 & parts+=($!)
compare status status -Xreturn-value-checker=full -Xconsistent-data-class-copy-visibility -Xno-param-assertions > status.log 2>&1 & parts+=($!)
# A process sees the API of one JDK.
"${direct[@]}" OptionRulesKt "$libraries" release "$data/release.kt" > release.log 2>&1 & parts+=($!)
"${direct[@]}" OptionRulesKt "$libraries" rules "$data"/rules/*.kt > rules.log 2>&1 & parts+=($!)
status=0
for part in "${parts[@]}"; do wait "$part" || status=1; done
cat {defaults,compatible,status,release,rules}.log
[[ $status == 0 ]] || { echo "FAIL options"; exit 1; }
echo "PASS options"
