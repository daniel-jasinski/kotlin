// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T, R> w(h: (T) -> R, g: (T, R) -> T): Pair<T, R> = TODO()
fun k(s: CharSequence) = s.length
fun f() = w({ k(it) }, { a, b -> "" })
