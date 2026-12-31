// K2: return type mismatch: expected 'Int', actual 'Int?'.
fun n(): Int? = 1
fun <T> p(m: MutableList<T>, b: () -> T): T = b()
fun f(m: MutableList<Int>) = p(m) { n() }
