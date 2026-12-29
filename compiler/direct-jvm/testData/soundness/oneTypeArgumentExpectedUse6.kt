// K2: one type argument expected. Use 'D<*>' if you do not intend to pass type arguments.
interface A<X, Y>; class B<X> : A<X, X>; class C<X, Y> : A<Y, X>; class D<Z> : A<Int, Int>
fun f(a: A<Int, Int>) = a is D
