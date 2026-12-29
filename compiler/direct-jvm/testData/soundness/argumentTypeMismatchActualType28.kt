// K2: argument type mismatch: actual type is 'Int', but 'Int & String' was expected.
fun f(a: Any) = if (a is Int || a is String) a.compareTo(1) else null
