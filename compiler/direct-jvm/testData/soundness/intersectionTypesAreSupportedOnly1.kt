// K2: intersection types are supported only for definitely non-nullable types: left part must be a type parameter w
inline fun <reified T> mk(): T = T::class.java.newInstance()
inline fun <reified T : Any> x(b: Boolean): T? = if (b) mk() else null
inline fun <reified T : Any> y(b: Boolean): T? = mk()
inline fun <reified T : Any> z(b: Boolean): T & Any = mk()
