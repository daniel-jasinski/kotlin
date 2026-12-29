// K2: cannot use 'Nothing' as reified type parameter.
inline fun <reified P : Any> p(t: String): P = TODO()
class R
inline fun <T : Any> i(e: () -> T?): R? = null
fun f() { i { try { p("") } catch (e: Exception) { null } } }
