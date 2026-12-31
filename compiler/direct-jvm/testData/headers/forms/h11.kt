package forms.h11
fun <A> k(c: Class<A>): A = TODO()
inline fun <reified T> h(): T = k(T::class.java)
inline fun <reified T> i() = k(T::class.java)
