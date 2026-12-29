// K2: missing return statement.
fun t(): Int { while (true) { try { return 1; if (true) { break } } catch (e: Exception) { return 2 } finally { println() } } }
