#!/usr/bin/env bash
# Compile modules of many files with one thread and with several: threads.sh
# Both have to write the same bytes or decline for the same reason.
set -euo pipefail
source "$(dirname "$0")/build.sh"
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Threads.kt" -d threads.jar
copies=$PWD/copies
cd "$root/../.."
# Not the options of the checks, which leave the threads two processors.
java "${access[@]}" -Xss16m -Xmx3g -cp "$out/threads.jar:$out/core.jar:$out/frontend.jar:$KOTLIN_CP" ThreadsKt \
    "$KOTLIN_CP:$out/frontend.jar" "$root/core" "$root/tests/box/passing.txt" "$copies"
echo "PASS the number of threads changes nothing"
