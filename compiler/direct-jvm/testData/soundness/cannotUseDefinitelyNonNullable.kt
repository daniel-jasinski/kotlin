// K2: cannot use definitely-non-nullable type as a reified type argument.
inline fun <reified T> f(x: T) {}
fun <T> g(x: T & Any) { f<T & Any>(x) }
