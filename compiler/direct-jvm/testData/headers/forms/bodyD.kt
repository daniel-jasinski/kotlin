package forms.bodyD
interface L<in A, out B>; interface BL<T> : L<Int, T>
fun f(p: List<L<Int, *>>, b: List<BL<*>>) = p + b
