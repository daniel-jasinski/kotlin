// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun String.component1() = 1; private operator fun String.component2() = 1
 inline fun test(p: String): Int { val (a, b) = p; return a + b } }
