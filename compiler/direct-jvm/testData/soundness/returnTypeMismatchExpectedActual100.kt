// K2: return type mismatch: expected 'String', actual 'Unit'.
fun t() { val r: () -> String = { val x: Int = TODO() } }
