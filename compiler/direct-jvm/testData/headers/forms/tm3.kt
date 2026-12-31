package forms.tm3
interface L<A, B>; class BL<A> : L<A, String>; class M(val p: List<L<Int, *>>, val b: BL<Int>?)
fun interface PF : (M) -> List<L<Int, *>>
val All = PF { it.p + (it.b?.let { listOf(it) }.orEmpty()) }
