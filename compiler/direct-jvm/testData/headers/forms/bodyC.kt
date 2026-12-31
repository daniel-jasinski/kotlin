package forms.bodyC
interface L<in A, out B>; interface BL<T> : L<Int, T>
class Meta(val p: List<L<Int, *>>, val body: BL<*>?)
val All: (Meta) -> List<L<Int, *>> = { it.p + (it.body?.let { listOf(it) }.orEmpty()) }
