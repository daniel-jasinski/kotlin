// K2: return type mismatch: expected 'Ab<*>?', actual 'Any'.
abstract class Ab<out T : Any> { abstract fun union(o: @UnsafeVariance T?): T? ; abstract fun add(o: @UnsafeVariance T?): T }
class A1(val s: String) : Ab<A1>() { override fun union(o: A1?): A1? = o ?: this; override fun add(o: A1?): A1 = o!! }
inline fun perform(a: Ab<*>?, o: Ab<*>?, op: Ab<*>.(Ab<*>?) -> Ab<*>?): Ab<*>? = a?.op(o)
fun f(a: Ab<*>, o: Ab<*>) = perform(a, o) { this.add(it) }
fun box() = (f(A1(""), A1("OK")) as A1).s
