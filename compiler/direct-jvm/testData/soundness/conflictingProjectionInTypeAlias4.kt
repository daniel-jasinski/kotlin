// K2: conflicting projection in type alias expansion in intermediate type 'MutableList<CONFLICTING-PROJECTION T (of typealias B<T>)>'.
typealias A<T> = MutableList<in T>
typealias B<T> = A<out T>
fun f(b: B<Int>) = 1
