package forms.nr3
interface A<T, S : A<T, S>>
interface B : A<Int, B>
fun f(a: A<*, B>) = 1
