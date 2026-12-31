#!/usr/bin/env bash
# Read the test data of the repository and random changes to it with the parser of the direct compiler and with K2's, and compare the trees.
# Arguments: seconds for the changes (60), a seed for them, and files or directories with other sources.
set -euo pipefail
source "$(dirname "$0")/build.sh"
"${compiler[@]}" -Werror -Xfriend-paths=core.jar -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root/tests/ParserCheck.kt" -d parser.jar
seconds=${1:-60}
seed=${2:-$RANDOM}
shift $(($# < 2 ? $# : 2))
[[ $# -gt 0 ]] || set -- "$root/../testData" "$root/testData" "$root/core"
java "${access[@]}" -Xmx3g -cp "parser.jar:core.jar:frontend.jar:$KOTLIN_CP" \
    org.jetbrains.kotlin.direct.ParserCheckKt "$out" "${WORKERS:-4}" "$seconds" "$seed" "$root/testData/parser/forms.txt" "$@"
