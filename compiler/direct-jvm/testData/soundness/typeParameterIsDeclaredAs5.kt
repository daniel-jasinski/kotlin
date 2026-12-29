// K2: type parameter 'T' is declared as 'out' but occurs in 'invariant' position in type 'MutableList<T (of class L<out T>)>?'.
class L<out T> { private val g: MutableList<T>? = null; fun h() = g }
