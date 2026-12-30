// K2: suspend function 'foo' cannot override non-suspend function 'fun foo(a: Int): Unit' defined in 'A'.
interface A { fun foo(a: Int) }
class C : A { override suspend fun foo(a: Int) {} }
