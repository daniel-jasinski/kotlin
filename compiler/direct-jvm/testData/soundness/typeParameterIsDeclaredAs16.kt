// K2: type parameter 'T' is declared as 'out' but occurs in 'invariant' position in type 'Q<T (of class L<out T>)>'.
open class Q<X>; class L<out T> { private inner class M : Q<T>(); private val m = M() }
