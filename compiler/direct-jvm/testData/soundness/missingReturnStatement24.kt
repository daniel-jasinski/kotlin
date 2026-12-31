// K2: missing return statement.
fun r4(x: StringBuilder, b: Int): Int { try { x.apply { return length } } catch (e: Exception) { return 1 } finally { println() } }
