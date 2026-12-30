// K2: public-API inline function cannot access non-public-API function.
class A { private infix fun String.foo(i: Int) {}
 inline fun test(p: String) { p foo 1 } }
