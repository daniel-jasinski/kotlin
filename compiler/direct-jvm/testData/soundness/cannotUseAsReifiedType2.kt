// K2: cannot use 'Nothing' as reified type parameter.
inline fun <reified P : Any> p(t: String): P = TODO()
class R
fun f() { val x = try { p("") } catch (e: Exception) { null } }
