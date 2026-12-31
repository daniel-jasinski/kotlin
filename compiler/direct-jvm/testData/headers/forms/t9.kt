package forms.t9
class C<T>(val c: Class<T>, val t: T?)
inline fun <reified T> f(x: T?): C<T?> = C(T::class.java, x)
