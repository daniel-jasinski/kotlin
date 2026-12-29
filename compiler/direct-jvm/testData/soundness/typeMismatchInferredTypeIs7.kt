// K2: type mismatch: inferred type is 'Int', but 'UInt' was expected.
fun t(b: Boolean, n: Long?): Boolean = (if (b) 42 else 1u) == 42
