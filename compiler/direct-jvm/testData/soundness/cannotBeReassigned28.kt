// K2: 'val' cannot be reassigned.
fun f(): Int { val r: Int; try { println() } catch (e: Exception) { r = 1; println(r) } finally { println() }; r = 2; return r }
