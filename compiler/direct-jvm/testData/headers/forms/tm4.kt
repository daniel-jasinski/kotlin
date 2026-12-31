package forms.tm4
interface L<A, B>; class BL<A> : L<A, String>
fun a(p: List<L<Int, *>>, b: BL<Int>?): List<L<Int, *>> = p + (b?.let { listOf(it) }.orEmpty())
