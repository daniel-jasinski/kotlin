package forms.nr10
interface L<T>
interface A<T, S : T>
fun f(a: A<out Number, Int>) = 1
