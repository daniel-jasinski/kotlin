// K2: missing return statement.
fun t(): Int { while (true) { try { return 1; if (true) { break } } finally { println() } } }
