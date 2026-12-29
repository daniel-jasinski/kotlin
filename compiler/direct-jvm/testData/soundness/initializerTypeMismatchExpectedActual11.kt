// K2: initializer type mismatch: expected 'String', actual 'Comparable<*> & Serializable'.
fun <T> t(a: suspend () -> T, b: T): T = b
fun f(g: () -> Int) { val x: String = t(g, "a") }
