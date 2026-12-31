// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> Unit): T = TODO()
fun k(s: Any) = 1
fun f() = w { k(it) }
