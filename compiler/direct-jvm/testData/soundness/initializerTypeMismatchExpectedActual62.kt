// K2: initializer type mismatch: expected 'String', actual 'Unit'.
fun u(x: Any?) {}
fun t(q: Boolean) { val x: String = try { u(TODO()) } finally {} }
