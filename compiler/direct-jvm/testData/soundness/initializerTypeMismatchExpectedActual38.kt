// K2: initializer type mismatch: expected 'Int', actual 'Class<T (of fun <T> mm) & Any>'.
inline fun <reified T> mm() { val x: Int = T::class.java }
