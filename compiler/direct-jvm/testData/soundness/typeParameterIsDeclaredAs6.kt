// K2: type parameter 'T' is declared as 'out' but occurs in 'in' position in type 'T (of class L<out T>)'.
class L<out T> { fun f() { class Q { fun u(x: T) {} } } }
