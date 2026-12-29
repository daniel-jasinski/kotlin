#!/usr/bin/env bash
# Compile every combination of a few choices, such as each modifier on each declaration in each place, and ask K2 about those the direct compiler accepts.
# Arguments: names of tables, or none for all.
set -euo pipefail
source "$(dirname "$0")/build.sh"
library=$(tr : '\n' <<< "$KOTLIN_CP" | grep -v kotlin-compiler-embeddable | grep -v coroutines | paste -sd:)
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root/tests/mutation/Mutation.kt" "$root/tests/mutation/Tables.kt" -d tables.jar
mkdir -p tmp
report=$out/tables-report.tsv
echo "Report: $report"
java "${access[@]}" -Xmx5g -Djava.io.tmpdir="$out/tmp" -Dkotlin.environment.keepalive=true -cp "tables.jar:core.jar:frontend.jar:$KOTLIN_CP" \
    Tables "$library" "$report" "${WORKERS:-4}" "$@" || { cut -c1-300 "$report"; exit 1; }
