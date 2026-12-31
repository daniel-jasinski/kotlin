// K2: type argument is not within its bounds: type parameter 'B (of interface M<A : CharSequence, B : A>)' must be
interface M<A : CharSequence, B : A>
typealias L<S, T> = M<S, T>
fun f(x: L<String, Int>) = x
