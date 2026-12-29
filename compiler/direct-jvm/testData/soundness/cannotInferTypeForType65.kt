// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> select(vararg x: T) = x[0]
fun g(x: Int) {}
val a2 = select(fun CharSequence.(a: Int) { g(a + this.length) }, { a: Int -> g(a + this.length) })
