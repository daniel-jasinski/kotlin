package forms.co1
interface I<A, B>; interface L<A, B>; interface BL<A, B> : L<A, B>
@JvmName("n1") fun <A : Any, O, X : L<A, O>> X.of() = 1
@JvmName("n2") fun <A : Any, O, X : L<A, List<O>>> X.of() = 2
@JvmName("n3") fun <A : Any, O, X : BL<A, O>> X.of() = 3
@JvmName("n4") fun <A : Any, O, X : BL<A, List<O>>> X.of() = 4
fun f(a: L<Int, Int>, b: L<Int, List<Int>>, c: BL<Int, Int>, d: BL<Int, List<Int>>) = a.of() + b.of() + c.of() + d.of()
