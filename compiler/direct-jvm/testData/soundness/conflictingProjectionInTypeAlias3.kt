// K2: conflicting projection in type alias expansion in intermediate type 'MutableList<CONFLICTING-PROJECTION Int>'.
typealias A<T> = MutableList<in T>
fun f(b: A<out Int>) = 1
