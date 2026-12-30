// K2: 'C' inherits conflicting members: 'suspend fun foo(a: Int): Unit' defined in 'A', 'fun foo(b: Int): Unit' defined in 'B'.
interface A { suspend fun foo(a: Int) }
interface B { fun foo(b: Int) }
class C : A, B { override fun foo(b: Int) {} }
