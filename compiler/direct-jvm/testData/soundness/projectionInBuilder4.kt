// K2: unresolved reference 'param' on receiver of type 'TypeVariable(T)'.
interface L<T2> { fun put(t: T2) }
interface P<T4> { fun p(): T4; fun q(r: (T4) -> Unit) }
class LI<T> : L<T> { val l = ArrayList<T>(); override fun put(t: T) { l.add(t) } }
class PI<T>(val t: T) : P<T> { override fun p() = t; override fun q(r: (T) -> Unit) { r(t) } }
fun <T1> lc(c: L<T1>.() -> Unit): List<T1> = LI<T1>().also(c).l
fun <T> L<T>.sub(x: T, p: P<out T>.() -> Unit) { PI(x).p() }
fun <T> L<T>.one(x: T, p: (P<out T>) -> Unit) { p(PI(x)) }
fun <T> L<T>.inn(x: T, p: (Comparable<T>) -> Unit) { }
fun <T> L<T>.ins(x: T, p: (Comparable<in T>) -> Unit) { }
fun <T> free(x: T, p: (P<out T>) -> Unit) { p(PI(x)) }
fun <T> freeList(x: T, p: (List<P<out T>>) -> Unit) { p(listOf(PI(x))) }
fun <T> back(x: T, p: (T) -> P<out T>): T = p(x).p()
class I(val param: Int)
fun box() = lc { put(I(1)); one(I(1)) { it.p().param } }.size.toString()
