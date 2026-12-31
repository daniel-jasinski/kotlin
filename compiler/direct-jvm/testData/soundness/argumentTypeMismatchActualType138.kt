// K2: argument type mismatch: actual type is 'Long', but 'Int' was expected.
fun a(b: Boolean) = if (b) listOf(1) else buildList { add(1L) }
