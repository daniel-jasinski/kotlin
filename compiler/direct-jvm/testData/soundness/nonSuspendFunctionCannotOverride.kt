// K2: non-suspend function 'foo' cannot override suspend function 'suspend fun foo(a: Int): Unit' defined in 'A'.
interface A { suspend fun foo(a: Int) }
class C : A { override fun foo(a: Int) {} }
