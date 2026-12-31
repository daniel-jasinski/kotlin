package forms.h12
fun <A> id(c: A): A = c
inline fun <reified T> h(): Class<T> = id(T::class.java)
