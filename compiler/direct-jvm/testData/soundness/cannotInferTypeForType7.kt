// K2: cannot infer type for type parameter 'R'. Specify it explicitly.
fun f(l: List<String>) { println(l.map(String::length)); println(l.fold(1, Int::minus.let { { a, b -> a } })) }
