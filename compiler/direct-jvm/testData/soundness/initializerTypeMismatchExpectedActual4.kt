// K2: initializer type mismatch: expected 'KSuspendFunction0<Unit>', actual 'KFunction0<Unit>'.
fun s() {}
fun f() { val x: kotlin.reflect.KSuspendFunction0<Unit> = ::s }
