package forms.ri2
inline fun <reified T : Any> mk(): T = T::class.java.newInstance()
inline fun <reified T : Any> x(b: Boolean): T? = if (b) mk() else null
inline fun <reified T : Any> y(b: Boolean): T? = mk()
inline fun <reified T : Any> z(b: Boolean): T = if (b) mk() else mk()
fun a() = x<String>(true)
