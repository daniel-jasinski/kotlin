// K2: non-reified type parameters cannot be used by catch parameters.
fun <T : Throwable> f() { try { } catch (e: T) { } }
