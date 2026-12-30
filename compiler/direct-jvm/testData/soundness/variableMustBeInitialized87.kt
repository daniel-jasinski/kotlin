// K2: variable 'w' must be initialized.
val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A { companion object {
var t: Int = ig { object { val z = w }.z }
val w: Int by lazy { 1 }
} }
