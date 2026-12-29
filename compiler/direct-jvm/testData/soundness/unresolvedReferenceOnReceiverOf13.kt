// K2: unresolved reference 'd' on receiver of type 'C'.
open class C { val s: C? = null; val n = 1 }; class D : C() { val d = 1 }
fun r(d: D, x: String) = true
inline fun inl(f: () -> Unit) { f() }
inline fun cross(crossinline f: () -> Unit) { val g = { f() }; g() }
inline fun noin(noinline f: () -> Unit) { f() }
fun plain(f: () -> Unit) { f() }
fun cond() = true
fun f(c: C) { var k = c; if (k is D) { inl { println(k.d); if (cond()) { k = D() }; println(k.d) } } }
