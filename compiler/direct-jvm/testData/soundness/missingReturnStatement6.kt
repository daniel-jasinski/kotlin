// K2: missing return statement.
fun f(): Int { while (true) { try { return 1 } finally { break } } }
