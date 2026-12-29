// K2: return type mismatch: expected 'Unit', actual 'Unit?'.
fun f(x: MutableList<Int>?): Unit = x?.clear()
