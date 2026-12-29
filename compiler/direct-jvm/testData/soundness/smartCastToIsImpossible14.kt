// K2: smart cast to 'D' is impossible, because 'k' is a local variable that is mutated in a capturing closure.
open class C { val s: C? = null; val n = 1 }; class D : C() { val d = 1 }
fun r(d: D, x: String) = true
inline fun inl(f: () -> Unit) { f() }
inline fun cross(crossinline f: () -> Unit) { val g = { f() }; g() }
inline fun noin(noinline f: () -> Unit) { f() }
fun plain(f: () -> Unit) { f() }
fun cond() = true
fun f(c: C) { var k = c; while (cond()) { if (k is D) plain { println(k.d) }; k = c } }
