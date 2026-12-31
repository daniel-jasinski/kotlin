package forms.g8
fun <A> k(c: Class<A>, l: MutableList<A>) = l
inline fun <reified T> g(l: MutableList<T>) = k(T::class.java, l)
