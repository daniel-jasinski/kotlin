// K2: initializer type mismatch: expected 'suspend (String) -> Unit', actual 'KSuspendFunction1<Int, Unit>'.
suspend fun s(i: Int = 1) {}
fun f() { val g: suspend () -> Unit = ::s; val h: suspend (Int) -> Unit = ::s; val k: suspend (String) -> Unit = ::s }
