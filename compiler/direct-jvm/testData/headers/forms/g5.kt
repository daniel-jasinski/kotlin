package forms.g5
class C<T>(val c: Class<T>, val t: (T) -> Unit)
inline fun <reified T> f(noinline m: (T) -> Unit): C<T> = C(T::class.java, m)
