// K2: argument type mismatch: actual type is 'T? (of fun <T> Collection<T>.f)', but 'T (of fun <T> Collection<T>.f)' was expected.
fun <T> Collection<T>.f(c: T?) { if (this is LinkedHashSet) { add(c) } }
