// K2: smart cast to 'String' is impossible, because 'x' is a local variable that is mutated in a capturing closure.
fun f(x: Int, y: Any?, z: Int) {}
fun r(b: () -> Unit): Any? = null
fun t() { var x: String? = null; if (x != null) f(x.length, r { x = "" }, x.length) }
