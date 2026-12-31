// K2: cannot infer type for type parameter 'S'. Specify it explicitly.
class M<A : CharSequence>(a: A)
typealias L<S> = M<S>
fun f() = L(1)
