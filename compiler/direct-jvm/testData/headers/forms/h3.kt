package forms.h3
fun <A> k(c: kotlin.reflect.KClass<*>, l: MutableList<A>) = l
inline fun <reified T> g(l: MutableList<T>) = k(T::class, l)
