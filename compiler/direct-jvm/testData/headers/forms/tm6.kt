package forms.tm6
interface L<A, B>; class BL<A> : L<A, String>
fun a(p: List<L<Int, *>>, b: List<BL<Int>>?) = p + b.orEmpty()
