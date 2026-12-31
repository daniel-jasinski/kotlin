// K2: argument type mismatch: actual type is 'MutableList<T (of fun <T> g)>', but 'MutableList<T (of fun <T> g) & A
fun <A : Any> k(c: kotlin.reflect.KClass<A>, l: MutableList<A>) = l
inline fun <reified T> g(l: MutableList<T>) = k(T::class, l)
