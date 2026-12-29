// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> id(x: T): T = x
fun <T> mk(): List<T> = listOf()
fun t() { id(mk()) }
