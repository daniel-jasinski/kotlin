// K2: initializer type mismatch: expected 'String', actual 'Unit'.
fun u(x: Any?) {}
fun t(q: Boolean) { val s: String = u(TODO()) }
