// K2: initializer type mismatch: expected '() -> Unit', actual 'KSuspendFunction0<Unit>'.
suspend fun s() {}
fun f() { val x: () -> Unit = ::s }
