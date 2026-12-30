// K2: return type mismatch: expected 'String', actual 'Any'.
fun u(x: Any?) {}
fun t(q: Boolean): String = if (q) u(TODO()) else ""
