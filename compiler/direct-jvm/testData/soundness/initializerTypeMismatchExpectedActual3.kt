// K2: initializer type mismatch: expected 'KFunction0<Unit>', actual 'KSuspendFunction0<Unit>'.
suspend fun s() {}
fun f() { val x: kotlin.reflect.KFunction0<Unit> = ::s }
