package forms.gd19
interface M<A : CharSequence>
typealias L<S> = (M<S>) -> S
fun f(x: L<String>) = x
