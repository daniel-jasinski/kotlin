// K2: type argument is not within its bounds: type parameter 'A (of interface M<A : CharSequence>)' must be subtype
interface M<A : CharSequence>
typealias L<S> = M<out S>
fun f(x: L<Any>) = x
