// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun g(a: List<String>) {}
fun f(x: List<Any>) { g(x.filterIsInstance()) }
