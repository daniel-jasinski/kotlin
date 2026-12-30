// K2: variable 'w' must be initialized.
val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
object A {
val t: Int = if (l.isEmpty()) w else 1
val w: Int = 1
}
