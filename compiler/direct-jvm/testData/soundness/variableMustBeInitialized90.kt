// K2: variable 'r' must be initialized.
fun f(): Int { val r: Int; try { r = 1 } finally { println(r) }; return r }
