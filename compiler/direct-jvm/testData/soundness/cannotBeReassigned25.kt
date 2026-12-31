// K2: 'val' cannot be reassigned.
fun f(): Int { val r: Int; try { r = 1 } finally { println() }; r = 2; return r }
