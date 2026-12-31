// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> T): T = TODO()
fun h(s: String) = s
fun f() = w { h(it) }
