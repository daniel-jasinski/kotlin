// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
class K { val g = 1 ; fun g() = "" }
fun f() { println(listOf(K()).map(K::g)) }
