// K2: 'C' inherits conflicting members: 'suspend fun foo(a: Int): Unit' defined in 'A', 'fun foo(a: Int): Unit' defined in 'B'.
interface A { suspend fun foo(a: Int) }
interface B { fun foo(a: Int) }
abstract class C : A, B
