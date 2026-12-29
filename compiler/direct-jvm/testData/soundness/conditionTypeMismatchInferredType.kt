// K2: condition type mismatch: inferred type is 'Int' but 'Boolean' was expected.
fun f(x: Any): Int = when (x) { is String if x.length -> 1; else -> 2 }
