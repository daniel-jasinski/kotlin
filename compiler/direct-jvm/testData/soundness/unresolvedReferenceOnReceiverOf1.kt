// K2: unresolved reference 'length' on receiver of type 'TypeVariable(T)'.
class M<I>(val v: I)
fun <T> w(g: (T, M<T>) -> Unit): T = TODO()
fun k(s: M<String>) = 1
fun f() = w { a, b -> a.length; k(b) }
