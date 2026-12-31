// K2: return type mismatch: expected 'Int', actual 'Int?'.
fun <T> n(x: T): T? = x
fun <T> p(m: MutableList<T>, b: () -> T): T = b()
fun f(m: MutableList<Int>) = p(m) { n(1) }
