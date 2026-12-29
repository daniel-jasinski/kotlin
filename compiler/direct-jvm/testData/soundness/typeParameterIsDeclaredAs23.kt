// K2: type parameter 'V' is declared as 'out' but occurs in 'in' position in type 'List<V (of class M<out V>)>'.
class M<out V> { fun <E : List<V>> f(e: E) {} }
