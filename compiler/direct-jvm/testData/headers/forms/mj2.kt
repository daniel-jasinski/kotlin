package forms.mj2
class M<I>(val v: I)
fun <T> w(g: (T, M<T>) -> Unit): T = TODO()
fun k(s: M<String>) = 1
fun f() = w { a, b -> k(b); a.length }
