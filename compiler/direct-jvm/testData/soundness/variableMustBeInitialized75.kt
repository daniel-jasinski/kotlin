// K2: variable 't' must be initialized.
val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val t: Int = l.map { ig { t } }.size
val w: Int = 1
}
