// K2: return type mismatch: expected 'UInt', actual 'Comparable<*>'.
fun f(b: Boolean, x: UInt): UInt = if (b) x else 1
