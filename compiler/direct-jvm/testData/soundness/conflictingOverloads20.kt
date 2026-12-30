// K2: conflicting overloads
class C { suspend fun foo(a: Int) {}
fun foo(a: Int) {} }
