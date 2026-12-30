// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun String.rangeTo(i: Int) = 1..2
 inline fun test(p: String) { p..1 } }
