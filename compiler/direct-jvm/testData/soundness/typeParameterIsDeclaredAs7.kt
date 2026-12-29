// K2: type parameter 'T' is declared as 'out' but occurs in 'in' position in type 'T (of class L<out T>)'.
class L<out T> { private inner class Q { fun u(x: T) {} }; fun g() = 1 }
