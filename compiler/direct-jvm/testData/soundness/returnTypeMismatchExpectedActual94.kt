// K2: return type mismatch: expected 'String', actual 'Unit'.
fun u(x: Any?) {}
fun t(f: () -> String) { t { u(TODO()) } }
