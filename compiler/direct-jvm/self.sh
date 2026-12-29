#!/usr/bin/env bash
# Let the core compiler compile itself, and the result compile itself again.
# Both have to write the same bytes.
set -euo pipefail
source "$(dirname "$0")/build.sh"
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root/tests/Self.kt" -d self.jar
self() {
    "${vm[@]}" -Xverify:all -Xss8m -cp "self.jar:$1:frontend.jar:$KOTLIN_CP" SelfKt "$KOTLIN_CP:$out/frontend.jar" "$2" "$root"/core/*.kt
}
self core.jar first
self first second
diff -qr first second
echo "PASS the compiler compiled itself"
