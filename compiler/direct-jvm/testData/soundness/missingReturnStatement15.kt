// K2: missing return statement.
fun t(): Int { outer@ while (true) { try { while (true) { return 1; break@outer } } finally { println() } } }
