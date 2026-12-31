package forms.nr2
interface A<T, S : A<T, S>>
interface B : A<Int, B>
fun f(a: A<out Int, B>) = 1
