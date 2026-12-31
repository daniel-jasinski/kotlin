package forms.mj6
class M<I>(val v: I)
fun <T> w(g: (T) -> Int, h: (M<T>) -> Unit): T = TODO()
fun k(s: String) = 1
fun f() = w({ k(it) }, { k(it.v) })
