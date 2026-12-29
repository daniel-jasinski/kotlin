// K2: type parameter 'T' is declared as 'out' but occurs in 'in' position in type 'L<T (of class L<out T>)>'.
class L<out T> { private fun g(x: T) {}; fun h(o: L<T>, x: T & Any) { g(x) } }
