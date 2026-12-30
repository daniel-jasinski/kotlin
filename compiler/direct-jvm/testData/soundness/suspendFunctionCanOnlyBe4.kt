// K2: suspend function 'suspend fun foo(a: Int): Unit' can only be called from a coroutine or another suspend function.
interface A { suspend fun foo(a: Int) }
interface B { fun foo(b: Int) }
fun t(x: Any) { if (x is A && x is B) { x.foo(1) } }
