// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T : Comparable<T>> mx(a: List<T>) = "OK"
fun f(x: List<Comparable<*>>) = mx(x)
