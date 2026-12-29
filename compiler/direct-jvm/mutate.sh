#!/usr/bin/env bash
# Change one place in programs the direct compiler accepts and ask K2 about every change it still accepts.
# Arguments: changes for each program, a seed, then test data paths relative to the checkout.
set -euo pipefail
source "$(dirname "$0")/build.sh"
count=${1:-8} seed=${2:-1}
shift $(( $# < 2 ? $# : 2 ))
library=$(tr : '\n' <<< "$KOTLIN_CP" | grep -v kotlin-compiler-embeddable | grep -v coroutines | paste -sd:)
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root/tests/mutation/Mutation.kt" -d mutation.jar
mkdir -p tmp
cd "$root/../.."
if [[ $# -gt 0 ]]; then find "$@" -name '*.kt' | sort > "$out/programs"
else
    { cat "$root/tests/box/passing.txt"; find compiler/testData/diagnostics/tests{,WithStdLib} -name '*.kt' ! -name '*.*.kt' | sort; } > "$out/programs"
fi
report=$out/mutation-report.tsv
echo "Report: $report"
java "${access[@]}" -Xmx5g -Djava.io.tmpdir="$out/tmp" -Dkotlin.environment.keepalive=true -cp "$out/mutation.jar:$out/core.jar:$out/frontend.jar:$KOTLIN_CP" \
    MutationKt "$out/programs" "$library" "$count" "$seed" "$report" "${WORKERS:-4}"
if [[ -s $report ]]; then cut -c1-200 "$report"; exit 1; fi
