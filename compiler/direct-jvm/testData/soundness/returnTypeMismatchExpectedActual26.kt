// K2: return type mismatch: expected 'Unit', actual 'Appendable!'.
fun f(a: Appendable): Unit = a.run { return@run append("a") }
