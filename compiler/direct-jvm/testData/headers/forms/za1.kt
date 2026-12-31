package forms.za1
interface LE<in I, out O>; interface L<in I, out O> : LE<I, O>; open class BL<out F> : LE<CharSequence, F>; class M(val p: List<L<String, *>>, val b: BL<*>?)
fun interface PF : (M) -> List<LE<String, *>>
val All = PF { it.p + (it.b?.let { listOf(it) }.orEmpty()) }
