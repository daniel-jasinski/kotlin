// K2: return type mismatch: expected 'Unit', actual 'Int'.
fun g(u: () -> Unit) { u() }
fun max(x: Int) { g { if (x == 1) { 2 } else { 3 } } ; g { return@g if (x == 1) { 2 } else { 3 } } }
