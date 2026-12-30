// OPTIONS: -jvm-default=no-compatibility
// ACCEPTED: compatibility
@JvmDefaultWithCompatibility interface A { fun f() = 1 }
// REFUSED: no compatibility
@JvmDefaultWithoutCompatibility interface A { fun f() = 1 }
