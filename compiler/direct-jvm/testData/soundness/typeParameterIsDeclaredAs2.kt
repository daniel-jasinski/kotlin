// K2: type parameter 'T' is declared as 'out' but occurs in 'in' position in type 'L<T (of class L<out T>)>'.
class L<out T> { private var v: T? = null; fun <R> h(o: L<T>) = o.v }
