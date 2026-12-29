// K2: one type argument expected. Use 'List<*>' if you do not intend to pass type arguments.
fun <T : Collection<String>> f(b: T) = if (b is List) b[0].length else 0
