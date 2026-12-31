// K2: 'val' cannot be reassigned.
fun f(): Int { val r: Int; try { r = 1 } catch (e: Exception) { r = 2 } finally { println() }; return r }
