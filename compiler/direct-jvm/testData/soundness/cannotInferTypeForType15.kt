// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun g(x: Int, y: Int = 1) = ""; fun g(x: Int, y: String = "") = 1
fun f(l: List<Int>) { println(l.map(::g)) }
