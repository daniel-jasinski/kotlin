#!/usr/bin/env bash
# Change modules of many files step by step: reuse.sh [changes for each module] [seed]
# What an earlier version left must not make a difference for what comes out.
set -euo pipefail
source "$(dirname "$0")/build.sh"
"${compiler[@]}" -Werror -Xfriend-paths=core.jar -classpath "$KOTLIN_CP:core.jar:frontend.jar" "$root"/tests/mutation/{Reuse,Libraries,Halves,Mutation}.kt -d reuse.jar
cd "$root/../.."
java "${access[@]}" -Xss16m -Xmx4g -cp "$out/reuse.jar:$out/core.jar:$out/frontend.jar:$KOTLIN_CP" ReuseKt \
    "$KOTLIN_CP:$out/frontend.jar" "${1:-20}" "${2:-1}" "$root/core" "$root/tests/box/passing.txt" "$root/testData/reuse/cases.txt" "$root/testData/reuse/layers"
echo "PASS reuse changes nothing"
