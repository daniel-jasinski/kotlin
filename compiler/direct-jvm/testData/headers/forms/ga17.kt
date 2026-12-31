package forms.ga17
typealias L<S, E> = M<S, S, E>
interface M<A : Any, B : Any, C : Any>
fun <S : Any, E : Any> f(x: L<S, E>) = x
