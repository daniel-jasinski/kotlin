// K2: 'val' cannot be reassigned.
val l = listOf(1)
fun <T> g(x: () -> T): T = x()
inline fun <T> ig(x: () -> T): T = x()
inline fun <T> cg(crossinline x: () -> T): T { val f = { x() }; return f() }
inline fun <T> ng(noinline x: () -> T): T = x()
class A {
val w: Int
init { while (l.isEmpty()) { w = 1 }; (fun(): Int { return w })(); w = 1 }
}
