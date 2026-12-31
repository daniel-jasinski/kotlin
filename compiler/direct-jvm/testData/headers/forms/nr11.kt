package forms.nr11
interface L<out T>
interface A<T, S : L<T>>
fun f(a: A<out Number, L<Int>>, b: A<*, L<Int>>) = 1
