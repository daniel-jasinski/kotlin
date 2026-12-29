// K2: type parameter 'V' is declared as 'in' but occurs in 'out' position in type 'Comparable<V (of class M<in V>)>'.
class M<in V> { fun <E : Comparable<V>> f(e: E) {} }
