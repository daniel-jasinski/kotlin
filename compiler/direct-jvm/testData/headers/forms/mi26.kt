package forms.mi26
class M<I : Any>(val g: (I) -> Unit, val t: (M<I>) -> String)
fun a(l: (Int) -> Unit, u: M<Int>.() -> String) = M({ l(it) }, { u(it) })
