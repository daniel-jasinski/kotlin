package forms.bodyB
interface L<in A, out B>
class Meta(val p: List<L<Int, *>>, val body: L<Int, *>?)
val All: (Meta) -> List<L<Int, *>> = { it.p + (it.body?.let { listOf(it) }.orEmpty()) }
