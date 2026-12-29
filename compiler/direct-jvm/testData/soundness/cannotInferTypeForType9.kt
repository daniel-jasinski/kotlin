// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun f(a: Any) { val x = emptyList() as List<String>; println(x) }
