// K2: missing return statement.
fun box(): String { while (true) { try { continue } finally { break } }; "OK" }
