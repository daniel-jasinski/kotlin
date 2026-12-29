// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> cp(x: List<out T>): List<T> = x
fun <T> mk(): List<T> = listOf()
fun t() { val z = cp(mk()) }
