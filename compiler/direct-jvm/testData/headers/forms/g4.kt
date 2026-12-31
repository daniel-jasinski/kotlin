package forms.g4
class C<T>(val c: Class<T>, val t: (T) -> Unit)
inline fun <reified T> f(noinline m: (T) -> Unit) = C(T::class.java, m)
