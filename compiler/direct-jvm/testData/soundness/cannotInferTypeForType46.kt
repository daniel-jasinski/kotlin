// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> g(): T = TODO()
fun f() = g<_>()
