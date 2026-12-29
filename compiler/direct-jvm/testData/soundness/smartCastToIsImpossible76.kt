// K2: smart cast to 'D' is impossible, because 'k' is a mutable property that could be mutated concurrently.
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
class M { var k: C = C(); fun f() { if (k is D) k.d } }
