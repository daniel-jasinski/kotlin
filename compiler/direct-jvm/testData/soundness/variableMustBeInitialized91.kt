// K2: variable 'r' must be initialized.
fun f(b: Boolean): Int { val r: Int; try { if (b) { r = 1 } } finally { println() }; return r }
