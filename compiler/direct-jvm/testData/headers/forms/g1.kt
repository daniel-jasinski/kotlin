package forms.g1
class C<T>(val c: Class<T>, val t: T?)
inline fun <reified T> f(x: T?) = C(T::class.java, x)
