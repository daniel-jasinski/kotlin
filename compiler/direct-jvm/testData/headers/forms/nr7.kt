package forms.nr7
interface L<T>
interface A<T, S : L<L<T>>>
fun f(a: A<*, L<L<*>>>) = 1
