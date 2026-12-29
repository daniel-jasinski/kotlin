// K2: return type mismatch: expected 'Int', actual 'Any'.
fun f(b: Boolean, c: Boolean) { val x: Int = b.let { if (it) 1 else if (c) 2 } }
