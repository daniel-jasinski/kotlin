// K2: return type mismatch: expected 'String', actual 'Unit'.
fun t() { var x = 1; val r: () -> String = { x = TODO() } }
