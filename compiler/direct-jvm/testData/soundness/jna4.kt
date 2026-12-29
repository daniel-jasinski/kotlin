// K2: return type mismatch: expected 'Any', actual 'Any?'.
fun <T> g(l: List<T>, x: T): T = x
fun f(l: MutableList<in String>): Any = g(l, 1)
