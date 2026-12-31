package forms.whenA
sealed interface C<S, P> { val s: S }
interface FC<S> : C<S, Int>; 
interface VC<S> : C<S, Int>
sealed interface C2<S, P>; interface FC2 : C2<Int, Int>; class VC2<S> : C2<S, Int>
fun f(c: C2<*, *>) = when (c) { is FC2 -> 1; is VC2 -> 2 }
fun g(c: C2<*, *>) = when (c) { is FC2 -> 1; is VC2<*> -> 2 }
fun h(c: C2<Int, Int>) = when (c) { is FC2 -> 1; is VC2 -> 2 }
