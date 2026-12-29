// K2: initializer type mismatch: expected 'Int', actual 'Class<T (of fun <T : CharSequence?> mm) & Any>'.
inline fun <reified T : CharSequence?> mm() { val x: Int = T::class.java }
