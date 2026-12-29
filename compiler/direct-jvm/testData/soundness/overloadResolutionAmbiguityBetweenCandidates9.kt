// K2: overload resolution ambiguity between candidates:
fun g(x: (Int) -> Int) = 1; fun g(x: (String) -> String) = "s"
fun h(x: Int) = 1; fun h(x: String) = ""
fun f() { println(g(::h)) }
