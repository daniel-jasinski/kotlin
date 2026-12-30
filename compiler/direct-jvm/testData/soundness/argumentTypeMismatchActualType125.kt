// K2: argument type mismatch: actual type is 'Int', but 'Byte' was expected.
fun f(x: ByteArray) = when (1) { in x -> 1; else -> 2 }
