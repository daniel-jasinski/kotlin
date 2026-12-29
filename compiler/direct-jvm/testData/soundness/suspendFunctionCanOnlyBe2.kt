// K2: suspend function 'suspend fun invoke(): Int' can only be called from a coroutine or another suspend function.
suspend fun s() = 1
fun f() { val x = ::s; x() }
