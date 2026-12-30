// K2: argument type mismatch: actual type is 'Int', but 'Long' was expected.
operator fun Int.contains(i: Long) = true
fun f() = when (1) { !in 1 -> 1; else -> 2 }
