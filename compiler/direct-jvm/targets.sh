#!/usr/bin/env bash
# Compile for an older JVM against a library for a newer one. Like K2, the compiler must not copy newer code.
set -euo pipefail
source "$(dirname "$0")/build.sh"
data="$root/testData/targets"
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Self.kt" -d self.jar & tools=$!
"${compiler[@]}" -jvm-target 21 -classpath "$KOTLIN_CP" "$data/Library.kt" -d library 2> /dev/null
wait $tools
compile() {
    "${vm[@]}" -Doptions="-jvm-target=$1" -cp "self.jar:core.jar:frontend.jar:$KOTLIN_CP" SelfKt "$KOTLIN_CP:$out/library" "$2-$1" "$data/$2.kt" > "$2-$1.log" 2>&1
}
for target in 1.8 11 17 21; do
    compile $target Calls || { cat Calls-$target.log; exit 1; }
    version=$(od -An -j7 -N1 -tu1 Calls-$target/CallsKt.class)
    [[ $version -eq $((${target#1.} + 44)) ]] || { echo "FAIL the class files for Java $target have version $version"; exit 1; }
done
for user in Function Getter Setter; do
    compile 21 $user || { cat $user-21.log; exit 1; }
    ! compile 17 $user && grep -q "inline function for a newer JVM" $user-17.log || { echo "FAIL $user"; cat $user-17.log; exit 1; }
done
echo "PASS targets"
