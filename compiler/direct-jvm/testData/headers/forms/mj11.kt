package forms.mj11
class M<I>(val v: I)
fun <T> w(g: (T) -> Unit, h: MutableList<T>.() -> Unit): T = TODO()
fun f() = w({ it.length }, { add("") })
