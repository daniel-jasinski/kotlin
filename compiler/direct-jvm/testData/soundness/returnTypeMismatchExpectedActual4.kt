// K2: return type mismatch: expected 'Int', actual 'Unit'.
fun f(e: Int) { val x: Int = run { when (e) { 1 -> 1 } } }
