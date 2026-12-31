// K2: argument type mismatch: actual type is 'MutableList<T (of fun <T> g)>', but 'MutableList<T (of fun <T> g) & A
fun <A> k(c: Class<A>, l: MutableList<A>) = l
inline fun <reified T> g(l: MutableList<T>) { val c = T::class.java; k(c, l) }
