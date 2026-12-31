// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> Unit): T = TODO()
fun <X> id(x: X) = x
fun k(s: CharSequence) = s.length
fun f() = w { k(id(it)) }
