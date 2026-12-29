// K2: cannot check for instance of erased type 'Array<Int>'.
fun <T> f(a: T) = a is Array<Int>
