package forms.g6
class C<T, R>(val c: Class<T>, val t: (T) -> R)
inline fun <reified T, R> f(noinline m: (T) -> R) = C(T::class.java, m)
inline fun <reified T, R> g(noinline m: (T) -> R) = C(T::class.java, { x -> m(x) })
inline fun <reified T, R> h(noinline m: (T) -> R): C<T, R> = C(T::class.java, { throw Error() })
