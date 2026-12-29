// K2: type parameter 'T' is declared as 'in' but occurs in 'out' position in type 'T (of class L<in T>)'.
class L<in T> { inner class M { fun f(): T = TODO() } }
