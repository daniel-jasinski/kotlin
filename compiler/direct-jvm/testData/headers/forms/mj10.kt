package forms.mj10
class M<I>(val v: I)
fun <T> w(g: (T) -> T, h: (M<T>) -> Unit): T = TODO()
fun k(s: M<String>) = 1
fun f() = w({ it }, { k(it) })
