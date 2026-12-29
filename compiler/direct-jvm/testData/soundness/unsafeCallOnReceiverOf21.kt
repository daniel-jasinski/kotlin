// K2: unsafe call on receiver of nullable type 'C?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
open class C { val s: C? = null; val n = 1 }; class D : C() { val d = 1 }
fun r(d: D, x: String) = true
inline fun inl(f: () -> Unit) { f() }
inline fun cross(crossinline f: () -> Unit) { val g = { f() }; g() }
inline fun noin(noinline f: () -> Unit) { f() }
fun plain(f: () -> Unit) { f() }
fun cond() = true
fun f(c: C) { var k: C? = c; inl { k!!.n }; println(k.n) }
