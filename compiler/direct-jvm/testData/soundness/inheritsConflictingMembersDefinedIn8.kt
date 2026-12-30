// K2: 'C' inherits conflicting members: 'suspend fun foo(a: Int): Unit' defined in 'C', 'fun foo(a: Int): Unit' defined in 'B'.
interface A<T> { suspend fun foo(a: T) }
interface B { fun foo(a: Int) }
interface C : A<Int>, B
