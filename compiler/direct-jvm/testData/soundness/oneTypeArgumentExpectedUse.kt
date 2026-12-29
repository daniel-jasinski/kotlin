// K2: one type argument expected. Use 'List<*>' if you do not intend to pass type arguments.
fun f(b: Any): Int = if (b is List) 1 else 0
