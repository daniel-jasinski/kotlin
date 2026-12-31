package forms.v3
class C<T>(val c: Class<T>)
inline fun <reified T> f(x: T)= C(T::class.java)
