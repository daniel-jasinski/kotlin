// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> Unit): T = TODO()
fun f() = w { it == 1 }
