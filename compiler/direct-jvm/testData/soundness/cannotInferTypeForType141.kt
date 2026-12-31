// K2: cannot infer type for type parameter 'I'. Specify it explicitly.
class M<I : Any, O>(val g: (I) -> O)
fun h(s: Int) = s
fun f(): M<Int, Int> = M({ h(it) })
fun g(l: (Int) -> List<String>) = M({ l(it).first() })
