// K2: type argument is not within its bounds: type parameter 'A (of interface M<A : Any, B : Any, C : Any>)' must b
interface M<A : Any, B : Any, C : Any>
typealias L<S> = M<S, S, S>
fun <S> f(x: L<S>) = x
