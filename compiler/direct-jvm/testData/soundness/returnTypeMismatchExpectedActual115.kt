// K2: return type mismatch: expected 'Class<T (of fun <T> g)>', actual 'Class<T (of fun <T> g) & Any>'.
inline fun <reified T> g(): Class<T> { val c = T::class.java; return c }
inline fun <reified T> h(): kotlin.reflect.KClass<*> { val c = T::class; return c }
