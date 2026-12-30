// K2: 'C' inherits conflicting members: 'fun foo(a: Int): Unit' defined in 'A', 'suspend fun foo(a: Int): Unit' defined in 'B'.
open class A { fun foo(a: Int) {} }
interface B { suspend fun foo(a: Int) }
abstract class C : A(), B
