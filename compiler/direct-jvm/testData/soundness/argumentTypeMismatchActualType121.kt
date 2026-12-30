// K2: argument type mismatch: actual type is 'Int', but 'Long' was expected.
operator fun Int.contains(i: Long) = true
fun f() { val x = 1; when (x) { in 1 -> 1; else -> 2 } }
