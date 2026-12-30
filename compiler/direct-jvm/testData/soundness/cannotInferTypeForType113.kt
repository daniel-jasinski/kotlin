// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> f(): T? = null
fun k(s: String) = 1
fun k(s: Int) = 2
fun main() { k(f()!!) }
