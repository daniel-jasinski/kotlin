// K2: cannot use definitely-non-nullable type as a reified type argument.
inline fun <reified T> f(x: T) {}
inline fun <reified T> g(x: T) { if (x != null) f<T & Any>(x) }
