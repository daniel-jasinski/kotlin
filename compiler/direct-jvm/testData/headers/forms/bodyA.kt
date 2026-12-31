package forms.bodyA
interface L<out A>
class Meta(val p: List<L<Int>>, val body: L<Int>?)
fun f(m: Meta) = m.p + (m.body?.let { listOf(it) }.orEmpty())
