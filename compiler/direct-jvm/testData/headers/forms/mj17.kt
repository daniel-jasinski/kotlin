package forms.mj17
class M<I>(val v: I)
fun <T> w(g: T.() -> Int, h: (M<T>) -> Unit): T = TODO()
fun k(s: M<String>) = 1
fun f() = w({ length }, { k(it) })
