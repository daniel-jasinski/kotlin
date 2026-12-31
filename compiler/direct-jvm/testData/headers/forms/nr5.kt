package forms.nr5
interface A<T, S : A<T, S>>
interface B : A<Int, B>
fun f(a: A<Int, out B>) = 1
