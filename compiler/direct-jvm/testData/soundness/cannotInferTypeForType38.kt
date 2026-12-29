// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> mk(): T = TODO()
fun f(l: List<String>) = l + mk()
