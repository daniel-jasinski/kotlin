// K2: argument type mismatch: actual type is '() -> Unit', but 'KSuspendFunction0<Unit>' was expected.
fun f(x: kotlin.reflect.KSuspendFunction0<Unit>) {}
fun g(h: () -> Unit) { f(h) }
