// K2: unresolved reference 'param' on receiver of type 'TypeVariable(T3)'.
interface L<T2>
fun <T1> lc(c: L<T1>.() -> Unit) {}
fun <T3> L<T3>.sub(p: P<out T3>.() -> Unit) {}
interface P<T4> { fun p(r: (T4) -> Unit) }
class I(val param: Int)
fun foo() { lc { sub<I> { p { it.param } } } }
