// K2: initializer type mismatch: expected 'suspend () -> String', actual 'KSuspendFunction0<Int>'.
suspend fun s() = 1
fun f() { val x = ::s; val y: suspend () -> Any? = x; val z: suspend () -> String = x }
