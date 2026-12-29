// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun <T> m(): List<T> = TODO()
fun <R> h(x: List<R>) = 1
fun f() { h(m()) }
