// K2: initializer type mismatch: expected 'KSuspendFunction0<Unit>', actual 'suspend () -> Unit'.
fun g() { val x: kotlin.reflect.KSuspendFunction0<Unit> = { } }
