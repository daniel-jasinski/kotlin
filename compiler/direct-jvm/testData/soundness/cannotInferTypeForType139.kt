// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> Unit): T = TODO()
fun k(s: CharSequence) = s.length
fun k(s: Int) = s
fun f() = w { k(it) }
