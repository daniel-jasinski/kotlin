package forms.v4
class C<T>(val c: Class<T>, val t: T?)
inline fun <reified T> f(x: T & Any)= C(T::class.java, x)
