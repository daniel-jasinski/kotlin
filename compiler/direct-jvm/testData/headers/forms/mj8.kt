package forms.mj8
class M<I>(val v: I)
fun <T, S> w(g: (T) -> S, h: (M<T>, S) -> Unit): S = TODO()
fun k(s: M<String>) = 1
fun f() = w({ it.length }, { a, b -> k(a) })
