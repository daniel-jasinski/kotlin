// K2: argument type mismatch: actual type is 'Int', but 'String' was expected.
fun a(b: Boolean) = if (b) listOf("") else buildList { add(1) }
