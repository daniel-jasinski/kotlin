// K2: return type mismatch: expected 'Int', actual 'C<T (of fun <T> f) & Any>'.
class C<T>(val c: Class<T>, val t: T?)
inline fun <reified T> f(x: T & Any): Int = C(T::class.java, x)
