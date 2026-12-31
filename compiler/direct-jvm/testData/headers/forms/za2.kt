package forms.za2
interface LE<in I, out O>; interface L<in I, out O> : LE<I, O>; open class BL<out F> : LE<CharSequence, F>; class M(val p: List<L<String, *>>, val b: BL<*>?)
fun f(it: M): List<LE<String, *>> = it.p + (it.b?.let { listOf(it) }.orEmpty())
