#!/usr/bin/env bash
# Measure the core compiler and K2 on the same sources: speed.sh [directory or file...]
# RUNS sets the number of compilations. Without a path the sources are those of core.
set -euo pipefail
source "$(dirname "$0")/build.sh"
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Speed.kt" -d speed.jar
libraries=${SPEED_CP:-$KOTLIN_CP:$out/frontend.jar}
[[ $# -gt 0 ]] || set -- "$root/core"
for which in direct k2; do
    # Not the options of the checks, which turn the optimizing JIT off.
    java "${access[@]}" -Xss16m -Xmx4g -cp "speed.jar:core.jar:frontend.jar:$KOTLIN_CP" SpeedKt "$which" "$libraries" "${RUNS:-45}" "$out/k2" "$@"
done
