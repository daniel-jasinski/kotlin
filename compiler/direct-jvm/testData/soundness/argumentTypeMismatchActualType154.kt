// K2: argument type mismatch: actual type is 'String', but 'Int' was expected.
fun a(b: Boolean) = when { b -> listOf(1); else -> buildList { add("") } }
