package forms.ri5
inline fun <reified T : Any> mk(): T = T::class.java.newInstance()
inline fun <reified T> y(b: Boolean): T & Any = mk()
