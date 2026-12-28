#!/usr/bin/env bash
# Standalone to keep the experiment independent of the bootstrapped compiler.
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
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
printf '%s' "$stdlib" > sources.cp
vm=(java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx2g --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow)
compiler=("${vm[@]}" -cp "$KOTLIN_CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 25)
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP" "$root"/src/*.kt -d frontend.jar
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:frontend.jar" "$root"/backend/*.kt -d backend.jar
stock=("${compiler[@]}" -Xcompanion-blocks-and-extensions -Xcollection-literals -jvm-default=no-compatibility -Xlambdas=indy -Xno-param-assertions -Xno-receiver-assertions -Xno-call-assertions)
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
"${stock[@]}" -classpath "$stdlib" -d k2-scoped "$scoped/Parameters.kt" "$scoped/Generic.kt"
for invalid in "$scoped"/Invalid*.kt; do
    if "${stock[@]}" -classpath "$stdlib" -d invalid "$invalid" >invalid.log 2>&1; then exit 1; fi
    grep -q 'error:' invalid.log
done
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:frontend.jar" "$root/tests/ResolverCheck.kt" -d resolver-check.jar
"${vm[@]}" -cp "resolver-check.jar:frontend.jar:$KOTLIN_CP" ResolverCheckKt sources.cp "$scoped/Parameters.kt" "$scoped/Generic.kt" "$scoped"/Invalid*.kt
compare generic "$scoped/Generic.kt"
compare casts "$data/Casts.kt"
binary="$data/binary"
"${stock[@]}" -classpath "$stdlib" -d dependency "$binary/DefaultLibrary.kt"
printf '%s:%s' "$out/dependency" "$stdlib" > sources.cp
compare window "$binary/Window.kt"
compare defaults "$binary/Defaults.kt"
classpath() {
    printf '%s' "$1-generic:$1-casts:$1-window:$1-defaults:dependency:$stdlib"
}
for producer in k2 direct; do
    "${stock[@]}" -classpath "$(classpath "$producer")" -d "consumer-$producer" "$root/tests/Consumer.kt"
    for runtime in k2 direct; do
        "${vm[@]}" -Xverify:all -cp "consumer-$producer:$(classpath "$runtime")" ConsumerKt
    done
done
diff -qr consumer-k2 consumer-direct
