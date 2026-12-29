// K2: overload resolution ambiguity between candidates
fun o(a: String?) = 1
fun o(a: Int?) = 2
fun f(x: String?) = if (x == null) o(x) else 3
fun box() = if (f(null) == 1) "OK" else "no"
