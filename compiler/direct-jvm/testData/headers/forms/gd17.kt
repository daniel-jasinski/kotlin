package forms.gd17
interface M<A : CharSequence, B : A>
typealias L<S, T> = M<S, T>
fun f(x: L<String, String>) = x
