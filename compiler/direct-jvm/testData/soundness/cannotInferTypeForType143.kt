// K2: cannot infer type for type parameter 'I'. Specify it explicitly.
class M<I : Any, O>(val g: (I) -> O, val s: (O, I) -> I)
class Ok(val c: String?) { fun copy(c: String?) = this }
fun g(l: (Ok) -> List<String>) = M({ l(it).first() }, { v, t -> t.copy(v.toString()) })
fun h(l: (Ok) -> List<String>) = g(l).g(Ok("")).length
