// K2: conflicting projection in type alias expansion in intermediate type '(out Int) -> Unit'.
typealias A<T> = (T) -> Unit
fun f(a: A<*>, b: A<in Int>, c: A<out Int>) = b(1)
