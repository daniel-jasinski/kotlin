// K2: suspend function 'suspend fun invoke(): Unit' can only be called from a coroutine or another suspend function.
suspend fun s() {}
fun f() { (::s)() }
