// K2: cannot use 'Nothing' as reified type parameter.
inline fun <reified P : Any> p(t: String): P = TODO()
inline fun <T : Any> i(e: () -> T?) {}
fun f() { i { if (true) p("") else null } }
