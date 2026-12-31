// K2: missing return statement.
fun r4(x: StringBuilder, b: Int): Int { try { x.apply { throw Exception() } } finally { println() } }
