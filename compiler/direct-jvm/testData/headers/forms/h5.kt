package forms.h5
fun <A> k(c: Class<A>, l: MutableList<A>) = l
inline fun <reified T : Any> g(l: MutableList<T>, m: MutableList<T?>) = k(T::class.java, m)
