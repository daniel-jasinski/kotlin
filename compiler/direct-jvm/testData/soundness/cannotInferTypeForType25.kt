// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> m(): List<T> = TODO()
fun h(x: Any?) = 1
fun f() { h(m()) }
