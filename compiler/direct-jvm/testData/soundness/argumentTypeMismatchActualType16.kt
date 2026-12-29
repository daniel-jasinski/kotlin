// K2: argument type mismatch: actual type is 'suspend () -> Unit', but 'KSuspendFunction0<Unit>' was expected.
fun f(x: kotlin.reflect.KSuspendFunction0<Unit>) {}
fun g() { f {} }
