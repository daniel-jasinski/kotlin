// K2: conflicting projection in type alias expansion in intermediate type 'I<out Int, in Int>'.
class I<in T, out R>
typealias A<T, R> = I<T, R>
fun f(b: A<out Int, in Int>) = 1
