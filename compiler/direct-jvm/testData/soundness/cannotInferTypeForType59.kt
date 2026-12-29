// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> id1(x: T): T = x
fun t() { id1(::id1) }
