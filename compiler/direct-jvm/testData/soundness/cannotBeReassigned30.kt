// K2: 'val' cannot be reassigned.
fun f(b: Boolean): Int { val r: Int; for (i in 0..3) { try { r = 1 } finally { println() } }; return 1 }
