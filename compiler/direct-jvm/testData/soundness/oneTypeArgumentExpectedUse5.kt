// K2: one type argument expected. Use 'B<*>' if you do not intend to pass type arguments.
interface A<X, Y>; class B<X> : A<X, X>; class C<X, Y> : A<Y, X>; class D<Z> : A<Int, Int>
fun f(a: A<Int, String>) = a is B
