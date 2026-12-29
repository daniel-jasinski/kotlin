// K2: missing return statement.
fun t(): Int { while (true) { try { return 1 } finally { break } } }
