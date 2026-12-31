package forms.g7
fun <A> k(c: Class<A>, l: List<A>) = l
inline fun <reified T> f(l: List<T>) = k(T::class.java, l)
inline fun <reified T> g(l: MutableList<T>) = k(T::class.java, l)
