// K2: argument type mismatch: actual type is 'String', but 'Int' was expected.
class M<I : Any>(val g: (I) -> Unit, val t: (M<I>) -> String)
fun a(l: (Int) -> Unit, u: M<String>.() -> String) = M({ l(it) }, { u(it) })
