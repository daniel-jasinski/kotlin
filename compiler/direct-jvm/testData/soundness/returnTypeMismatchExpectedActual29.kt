// K2: return type mismatch: expected 'Unit?', actual 'Int'.
fun f(l: String?): Unit = l?.let { it.length } ?: 1.run { 5 }
