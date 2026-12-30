// K2: return type mismatch: expected 'String', actual 'Unit'.
fun u(x: Any?) {}
fun t() { val r: () -> String = { u(TODO()) } }
