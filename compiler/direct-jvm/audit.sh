#!/usr/bin/env bash
# Run from the checkout. The sample sources are never loaded as bytecode.
set -euo pipefail
source "$(dirname "$0")/build.sh"
deps="backend.jar:frontend.jar:$KOTLIN_CP"
"${compiler[@]}" -Werror -classpath "$deps" "$root/tests/BoxAudit.kt" -d audit.jar
"${vm[@]}" -cp "audit.jar:$deps" BoxAuditKt "$stdlib" "$root/../testData/codegen/box" "${stockFlags[@]}"
