// K2: initializer type mismatch: expected '() -> Any?', actual 'KSuspendFunction0<Int>'.
suspend fun s() = 1
fun f() { val x = ::s; val y: () -> Any? = x }
