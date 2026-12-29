// K2: cannot check for instance of erased type 'Array<Nothing>'.
typealias A<T> = Array<T>
fun f(a: Any) = a is A<Nothing>
