// K2: cannot infer type for type parameter 'I'. Specify it explicitly.
class M<I : Any, O>(val g: (I) -> O)
fun h(s: String) = s.length
fun f() = M({ h(it) })
