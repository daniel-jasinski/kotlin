// K2: argument type mismatch: actual type is 'T? (of fun <T> f)', but 'T (of fun <T> f)' was expected.
fun <T> f(s: LinkedHashSet<T>, c: T?) { s.add(c) }
