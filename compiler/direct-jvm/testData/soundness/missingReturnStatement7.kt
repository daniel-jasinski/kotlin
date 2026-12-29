// K2: missing return statement.
fun f(): Int { while (true) { try { throw Exception() } finally { break } } }
