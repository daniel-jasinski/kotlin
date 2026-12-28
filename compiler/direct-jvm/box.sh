#!/usr/bin/env bash
# Run upstream box tests through the Kotlin test framework with the direct compiler.
# Arguments are test data paths relative to the checkout, then runner options.
set -euo pipefail
source "$(dirname "$0")/build.sh"
gradle=${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1
cached() {
    local name=${1%/*}
    local jar=("$gradle/$1"/*/"${name##*/}-${1##*/}.jar")
    [[ -f ${jar[0]} ]] || { echo "Missing $1. Set BOX_CP and BOX_KOTLIN_TEST." >&2; exit 1; }
    printf '%s' "${jar[0]}"
}
if [[ -z ${BOX_CP:-} ]]; then
    # The framework is built against the unshaded compiler, so the embeddable one cannot share its class path.
    BOX_CP=$(tr : '\n' <<< "$KOTLIN_CP" | grep -v kotlin-compiler-embeddable | paste -sd:)
    for dependency in org.jetbrains.kotlin/kotlin-compiler/2.5.0 \
        org.jetbrains.kotlin/kotlin-compiler-internal-test-framework/2.5.0 \
        org.jetbrains.kotlin/kotlin-stdlib-jdk8/2.5.0 \
        org.junit.jupiter/junit-jupiter-api/5.14.4 org.junit.platform/junit-platform-commons/1.14.4 \
        org.junit.platform/junit-platform-engine/1.14.4 org.junit.platform/junit-platform-launcher/1.14.4 \
        org.opentest4j/opentest4j/1.3.0; do
        BOX_CP="$BOX_CP:$(cached "$dependency")"
    done
fi
library() { tr : '\n' <<< "$BOX_CP" | awk -v name="/$1-[0-9][^/]*[.]jar\$" '$0 ~ name {print; exit}'; }
kotlinTest=${BOX_KOTLIN_TEST:-$(cached org.jetbrains.kotlin/kotlin-test/2.5.0)}
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:frontend.jar:backend.jar" "$root/tests/box/DirectBridge.kt" -d bridge.jar
"${compiler[@]}" -Werror -classpath "$BOX_CP" "$root/tests/box/DirectJvmFacade.kt" "$root/tests/box/DirectBoxRunner.kt" -d box.jar
mkdir -p tmp "$build/box-cache"
echo "Report: $out/box-report.tsv"
roots=()
while [[ $# -gt 0 && $1 != --* ]]; do roots+=("$1"); shift; done
[[ ${#roots[@]} -gt 0 ]] || roots=(compiler/testData/codegen/box)
# The framework resolves test data relative to the checkout.
cd "$root/../.."
java "${access[@]}" -Xmx3g -Djava.io.tmpdir="$out/tmp" -Didea.home.path="$out" -Didea.ignore.disabled.plugins=true \
    -Ddirect.jvm.classpath="$out/bridge.jar:$out/backend.jar:$out/frontend.jar:$KOTLIN_CP" \
    -Ddirect.jvm.cache="$build/box-cache" \
    -Ddirect.jvm.annotations="$(library annotations)" \
    -Dorg.jetbrains.kotlin.test.kotlin-stdlib="$(library kotlin-stdlib)" \
    -Dorg.jetbrains.kotlin.test.kotlin-stdlib-jdk8="$(library kotlin-stdlib-jdk8)" \
    -Dorg.jetbrains.kotlin.test.kotlin-reflect="$(library kotlin-reflect)" \
    -Dorg.jetbrains.kotlin.test.kotlin-script-runtime="$(library kotlin-script-runtime)" \
    -Dorg.jetbrains.kotlin.test.kotlin-test="$kotlinTest" \
    -cp "$out/box.jar:$BOX_CP" DirectBoxRunnerKt --passing "$root/tests/box/passing.txt" --report "$out/box-report.tsv" \
    "${roots[@]}" "$@"
