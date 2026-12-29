// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun f(x: List<Any>?) { val a: List<String>? = x?.filterIsInstance() }
