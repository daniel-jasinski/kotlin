// K2: type parameter 'T' is declared as 'out' but occurs in 'invariant' position in type 'T (of class L<out T>)'.
class L<out T>(x: T) { var x: T = x; private set; fun f(l: L<Any?>) { l.x = 1 } }
