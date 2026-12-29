// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun f(l: List<String>) { val a = l.flatMap { it } }
