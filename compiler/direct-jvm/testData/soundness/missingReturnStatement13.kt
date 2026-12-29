// K2: missing return statement.
fun t(): Int { while (true) { try { throw RuntimeException(); break } finally { println() } } }
