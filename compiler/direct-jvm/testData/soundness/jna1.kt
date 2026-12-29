// K2: return type mismatch: expected 'Any', actual 'Any?'.
fun <T> g(l: List<T>, x: T): T = x
fun f(l: List<*>): Any = g(l, "")
