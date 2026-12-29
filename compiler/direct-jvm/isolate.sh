#!/usr/bin/env bash
# Keep one marked error at a time in the diagnostics tests and ask K2 about every program the direct compiler still accepts.
# Arguments are test data paths relative to the checkout.
set -euo pipefail
source "$(dirname "$0")/build.sh"
library=$(tr : '\n' <<< "$KOTLIN_CP" | grep -v kotlin-compiler-embeddable | grep -v coroutines | paste -sd:)
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root"/tests/mutation/{Mutation,Isolation}.kt -d mutation.jar
mkdir -p tmp
cd "$root/../.."
[[ $# -gt 0 ]] || set -- compiler/testData/diagnostics/tests{,WithStdLib}
find "$@" -name '*.kt' ! -name '*.*.kt' | sort > "$out/programs"
lists=compiler/fir/checkers/checkers-component-generator/src/org/jetbrains/kotlin/fir/checkers/generator/diagnostics
report=$out/isolation-report.tsv
echo "Report: $report"
java "${access[@]}" -Xmx5g -Djava.io.tmpdir="$out/tmp" -Dkotlin.environment.keepalive=true -cp "$out/mutation.jar:$out/core.jar:$out/frontend.jar:$KOTLIN_CP" \
    Isolation "$out/programs" "$library" "$lists/FirDiagnosticsList.kt:$lists/FirJvmDiagnosticsList.kt" "$report" "${WORKERS:-4}"
if grep -v '^UNPROVED' "$report" | cut -c1-200; then exit 1; fi
