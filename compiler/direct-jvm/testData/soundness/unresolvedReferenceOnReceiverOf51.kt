// K2: unresolved reference 'd' on receiver of type 'C'.
open class C { val s: C? = null; val n = 1 }; class D : C() { val d = 1 }
fun r(d: D, x: String) = true
inline fun inl(f: () -> Unit) { f() }
inline fun cross(crossinline f: () -> Unit) { val g = { f() }; g() }
inline fun noin(noinline f: () -> Unit) { f() }
fun plain(f: () -> Unit) { f() }
fun cond() = true
inline fun inl2(f: () -> Unit, x: Int) { f() }
inline fun inl3(x: Int, f: () -> Unit) { f() }
fun plain2(f: () -> Unit, i: Int) { }
fun f(c: C, e: C) { var k = c; if (k is D) { while (cond()) { k.d; object { init { k = e }; val z = k.d } } } }
