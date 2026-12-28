#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/build.sh"
printf '%s' "$stdlib" > sources.cp
stock=("${compiler[@]}" "${stockFlags[@]}")
direct=("${vm[@]}" -cp "backend.jar:frontend.jar:$KOTLIN_CP" CompilerKt)
compare() {
    local module=$1
    shift
    "${stock[@]}" -module-name "$module" -classpath "$(cat sources.cp)" -d "k2-$module" "$@"
    "${direct[@]}" sources.cp "$module" "direct-$module" "$@"
    diff -qr "k2-$module" "direct-$module"
    echo "PASS $module matched K2"
}
data="$root/testData"
compare ordinary "$data"/{Cross,Calls,Collision,Record,Construct,Product,Contracts,Implementations,GenericContracts,Predicates}.kt
compare members "$data"/{MemberShapes,MemberContains,Shadow}.kt
printf 'package sample.calc\nfun broken() = missingTarget()\n' >Broken.kt
if "${direct[@]}" sources.cp erroneous partial "$data/Cross.kt" Broken.kt >negative.log 2>&1; then exit 1; fi
grep -q UnsupportedKotlin negative.log
test ! -e partial
echo "PASS rejected input published nothing"
scoped="$root/testData/scoped"
"${stock[@]}" -classpath "$stdlib" -d k2-scoped "$scoped/Parameters.kt" "$scoped/Generic.kt" "$scoped/Flow.kt" "$scoped/Receivers.kt"
for invalid in "$scoped"/Invalid*.kt; do
    if "${stock[@]}" -classpath "$stdlib" -d invalid "$invalid" >invalid.log 2>&1; then exit 1; fi
    grep -q 'error:' invalid.log
done
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:frontend.jar" "$root/tests/ResolverCheck.kt" -d resolver-check.jar
"${vm[@]}" -cp "resolver-check.jar:frontend.jar:$KOTLIN_CP" ResolverCheckKt sources.cp "$scoped/Parameters.kt" "$scoped/Generic.kt" "$scoped/Flow.kt" "$scoped/Receivers.kt" "$scoped"/Invalid*.kt
compare generic "$scoped/Generic.kt"
compare casts "$data/Casts.kt"
binary="$data/binary"
"${stock[@]}" -classpath "$stdlib" -d dependency "$binary/DefaultLibrary.kt"
printf '%s:%s' "$out/dependency" "$stdlib" > sources.cp
compare window "$binary/Window.kt"
compare defaults "$binary/Defaults.kt"
compare order "$data/Ordered.kt" "$data/Extensions.kt" "$binary/Evaluation.kt"
compare builtins "$data/Builtins.kt"
"${stock[@]}" -classpath "$(cat sources.cp)" -d k2-shadowed "$data/Shadowed.kt"
if "${direct[@]}" sources.cp shadowed direct-shadowed "$data/Shadowed.kt" >shadowed.log 2>&1; then exit 1; fi
grep -q 'competing built-in member' shadowed.log
test ! -e direct-shadowed
echo "PASS declined an unresolved built-in before selecting a shadowed extension"
classpath() {
    printf '%s' "$1-generic:$1-order:$1-builtins:$1-casts:$1-window:$1-defaults:dependency:$stdlib"
}
for producer in k2 direct; do
    "${stock[@]}" -classpath "$(classpath "$producer")" -d "consumer-$producer" "$root/tests/Consumer.kt"
    for runtime in k2 direct; do
        "${vm[@]}" -Xverify:all -cp "consumer-$producer:$(classpath "$runtime")" ConsumerKt
    done
done
diff -qr consumer-k2 consumer-direct
