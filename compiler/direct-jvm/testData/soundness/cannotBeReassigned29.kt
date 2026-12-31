// K2: 'val' cannot be reassigned.
fun f(b: Boolean): Int { val r: Int; try { try { println() } finally { r = 1 } } catch (e: Exception) { r = 1 }; return r }
