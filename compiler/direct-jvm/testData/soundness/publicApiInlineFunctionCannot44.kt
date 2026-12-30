// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun String.iterator() = listOf(1).iterator()
 inline fun test(p: String): Int { for (x in p) return x; return 1 } }
