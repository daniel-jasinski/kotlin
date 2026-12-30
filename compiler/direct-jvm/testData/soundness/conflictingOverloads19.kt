// K2: conflicting overloads
interface A { suspend fun foo(a: Int) }
interface B { fun foo(b: Int) }
class C : A, B { override suspend fun foo(a: Int) {}
override fun foo(b: Int) {} }
