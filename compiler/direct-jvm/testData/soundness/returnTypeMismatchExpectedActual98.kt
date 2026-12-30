// K2: return type mismatch: expected 'String', actual 'Unit'.
fun t(q: Boolean) { val r: () -> String = { if (q) TODO() } }
