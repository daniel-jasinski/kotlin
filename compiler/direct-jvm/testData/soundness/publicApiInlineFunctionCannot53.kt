// K2: public-API inline function cannot access non-public-API function.
class A { private operator fun Int.inc(): Int = 1; private operator fun String.inc(): String = ""
 inline fun test(p: String) { var x = p; x++ } }
