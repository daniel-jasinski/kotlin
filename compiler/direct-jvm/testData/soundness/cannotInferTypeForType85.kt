// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> make(): T = null!!
val Any.x get() = 1
val r = ::make::x
