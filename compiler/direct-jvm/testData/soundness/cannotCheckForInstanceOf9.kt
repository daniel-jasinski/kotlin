// K2: cannot check for instance of erased type 'Array<Int>'.
fun f(a: Array<out Any>) = a is Array<Int>
