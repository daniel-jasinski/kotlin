// K2: one type argument expected. Use 'List<*>' if you do not intend to pass type arguments.
fun f(b: Any): Any? = if (b is Collection<*> && b is List) b.size else 0
