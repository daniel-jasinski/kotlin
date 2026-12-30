// K2: return type mismatch: expected 'String', actual 'Unit'.
fun t(a: Array<Int>) { val r: () -> String = { a[0] = TODO() } }
