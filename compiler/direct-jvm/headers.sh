#!/usr/bin/env bash
# Compile a library with K2, then code that uses it with K2 and with the direct compiler,
# and compare what other code can see of the resulting classes.
set -euo pipefail
source "$(dirname "$0")/build.sh"
data="$root/testData/headers"
"${compiler[@]}" -Werror -classpath "$KOTLIN_CP:core.jar" "$root"/tests/{Self,Headers}.kt -d headers.jar & tools=$!
"${compiler[@]}" -nowarn -classpath "$KOTLIN_CP" "$data"/library/*.kt -d library
# Gradle names modules like this. K2 leaves the name "main" out of the metadata.
module=direct:header-check
"${compiler[@]}" -nowarn -module-name "$module" -classpath "$KOTLIN_CP:library" "$data"/{user,forms}/*.kt -d k2 & stock=$!
wait $tools
"${vm[@]}" -Xss8m -Dmodule="$module" -cp "headers.jar:core.jar:frontend.jar:$KOTLIN_CP" SelfKt "$KOTLIN_CP:$out/library" direct "$data"/{user,forms}/*.kt
wait $stock
"${vm[@]}" -cp "headers.jar:$KOTLIN_CP" HeadersKt k2 direct
