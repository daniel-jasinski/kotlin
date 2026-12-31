// K2: type argument is not within its bounds: type parameter 'S (of interface A<T, S : L<L<T>>>)' must be subtype o
interface L<T>
interface A<T, S : L<L<T>>>
fun f(a: A<*, L<L<Int>>>) = 1
