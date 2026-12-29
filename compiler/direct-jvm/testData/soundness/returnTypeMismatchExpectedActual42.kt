// K2: return type mismatch: expected 'Unit', actual 'Int'.
fun max(x: Int) { return when (x) { 1 -> { 2 }; else -> { 3 } } }
