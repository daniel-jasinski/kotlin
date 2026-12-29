// K2: type parameter 'T' is declared as 'out' but occurs in 'in' position in type 'T (of class L<out T>)'.
class L<out T> { val <R : T> R.f: Int get() = 1 }
