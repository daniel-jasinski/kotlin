package forms.tm5
interface L<A, B>; class BL<A> : L<A, String>
fun a(p: List<L<Int, *>>, b: BL<Int>?) = p + (b?.let { listOf(it) }.orEmpty())
fun c(p: List<L<Int, *>>, b: List<BL<Int>>) = p + b
fun d(p: List<L<Int, *>>, b: BL<Int>?) = p + b?.let { listOf(it) }.orEmpty()
fun e(p: List<L<Int, *>>, b: BL<Int>?) = p + (b?.let { listOf(it) } ?: emptyList())
