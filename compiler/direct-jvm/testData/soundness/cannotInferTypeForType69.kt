// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
fun t() { select(fun CharSequence.(a: Int) {  }, { a: Int -> g(a) }, { a: Int -> g(a) }) }
