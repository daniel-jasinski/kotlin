// K2: bound callable reference cannot be created on receiver of nullable type 'A?'.
class A { suspend fun m() {} }
fun f(a: A?) { val x: suspend () -> Unit = a::m }
