// K2: missing return statement.
fun t(): Int { run { try { return 1; return@run } finally { println() } } }
