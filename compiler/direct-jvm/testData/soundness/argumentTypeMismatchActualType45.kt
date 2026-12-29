// K2: argument type mismatch: actual type is 'Collection<T? (of fun <T> f)>', but 'Collection<out T (of fun <T> f)>' was expected.
fun <T> f(s: LinkedHashSet<T>, c: Collection<T?>) { s.addAll(c) }
