// K2: return type mismatch: expected 'Int', actual 'StringBuilder'.
fun f(a: StringBuilder): Int = a.run { a.apply { return@run 1 } }
