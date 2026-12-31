// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> Unit): T = TODO()
fun k(s: CharSequence) = s.length
fun k2(s: Comparable<String>) = 1
fun f() = w { k(it); k2(it) }
