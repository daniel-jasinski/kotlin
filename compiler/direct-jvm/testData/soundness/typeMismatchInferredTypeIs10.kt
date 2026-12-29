// K2: type mismatch: inferred type is 'Int', but 'UInt' was expected.
fun f(b: Boolean) = if (b) 1 else 1u
fun box() = f(true).toString() + "K"
