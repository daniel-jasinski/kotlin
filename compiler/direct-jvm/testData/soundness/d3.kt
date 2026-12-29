// K2: suspend function 'suspend fun l(x: Int = ...): Int' can only be called from a coroutine or another suspend function.
fun f() { suspend fun l(x: Int = 1): Int = x
 l() }
