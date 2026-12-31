// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> w(g: (T) -> Unit): T = TODO()
fun k(s: CharSequence) = s.length
fun f() = w { val x = it; k(x) }
