package forms.nr12
interface L<in T>
interface A<T, S : L<T>>
fun f(b: A<*, L<Int>>) = 1
