// K2: return type mismatch: expected 'Int', actual 'Any'.
fun f(e: Int) { val g: (Int) -> Int = { if (it > 1) 1 else if (it > 2) 3 } }
