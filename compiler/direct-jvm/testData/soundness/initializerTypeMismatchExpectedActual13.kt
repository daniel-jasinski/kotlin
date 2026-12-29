// K2: initializer type mismatch: expected 'KSuspendFunction0<Unit>', actual 'suspend () -> Unit'.
val x: kotlin.reflect.KSuspendFunction0<Unit> = { }
val y: kotlin.reflect.KSuspendFunction0<Unit> = suspend { }
