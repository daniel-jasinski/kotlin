// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T> find(id: Int): List<T> = emptyList()
fun f(a: Any) { val x = find(1) as List<String>; println(x) }
