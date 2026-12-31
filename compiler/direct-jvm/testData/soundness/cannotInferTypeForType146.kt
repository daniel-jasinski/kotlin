// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> Unit): List<T> = TODO()
fun k(s: Int) = 1
fun f(b: Boolean) = if (b) w { k(it) } else emptyList()
