// K2: return type mismatch: expected 'String', actual 'Unit'.
fun u(x: Any?) {}
fun t(q: Boolean) { val x: String = "".let { u(TODO()) } }
