package forms.h2
fun <A> k(l: MutableList<A>, c: Class<A>) = l
inline fun <reified T> g(l: MutableList<T>) = k(l, T::class.java)
