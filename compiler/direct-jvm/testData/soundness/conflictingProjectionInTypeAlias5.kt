// K2: conflicting projection in type alias expansion in intermediate type 'List<in T (of typealias B<T>)>'.
typealias A<T> = List<T>
typealias B<T> = A<in T>
val x: B<Int>? = null
