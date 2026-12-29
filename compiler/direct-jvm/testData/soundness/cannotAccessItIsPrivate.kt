// K2: cannot access 'suspend fun m(): Unit': it is private in 'A'.
class A { private suspend fun m() {} }
fun f(a: A) { val x: suspend () -> Unit = a::m }
