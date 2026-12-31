// K2: variable 'r' must be initialized.
fun f(b: Boolean): Int { val r: Int; try { r = 1 } finally { val q = { r }; println() }; return r }
