// K2: one type argument expected. Use 'Collection<*>' if you do not intend to pass type arguments.
fun f(b: MutableList<String>) = if (b is Collection) b.size else 0
