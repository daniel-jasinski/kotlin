// K2: missing return statement.
fun t(): Int { while (true) { try { println() } catch (e: Exception) { return 2; break } finally { println() } } }
