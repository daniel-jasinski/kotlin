// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> f(): T? = null
fun main() { println(f()!!) }
