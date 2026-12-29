// K2: return type mismatch: expected 'UInt', actual 'Comparable<*>'.
fun <T> g(x: List<T>, y: T): T = y
fun f(x: List<UInt>): UInt = g(x, 1)
