// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun f(x: List<Any>?) { val a: Any? = x?.let { emptyList() } }
