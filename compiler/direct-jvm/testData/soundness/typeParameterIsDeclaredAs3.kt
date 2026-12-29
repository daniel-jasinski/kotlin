// K2: type parameter 'T' is declared as 'in' but occurs in 'out' position in type 'L<T (of class L<in T>)>'.
class L<in T> { private val v: T? = null; fun h(x: L<T>) = 1 }
