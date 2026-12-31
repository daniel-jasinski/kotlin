package forms.t8
class C<T>(val c: Class<T>, val t: T?)
inline fun <reified T> f(x: T?): C<T & Any> = C(T::class.java, x)
