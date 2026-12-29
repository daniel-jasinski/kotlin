// K2: overload resolution ambiguity between candidates
fun o(x: Int) = 1
fun o(x: String) = 2
fun f(d: String) { if (d == null) { o(d) } }
