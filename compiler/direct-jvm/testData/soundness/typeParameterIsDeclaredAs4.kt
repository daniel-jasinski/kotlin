// K2: type parameter 'T' is declared as 'out' but occurs in 'in' position in type 'T (of class L<out T>)'.
class L<out T> { private fun g(x: @UnsafeVariance T) {}; fun h(o: L<Any?>, x: T) { g(x); o.g(1) } }
