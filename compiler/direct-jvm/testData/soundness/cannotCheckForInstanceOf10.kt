// K2: cannot check for instance of erased type 'Array<Int>'.
fun f(a: Any) = when (a) { is Array<Int> -> 1; else -> 2 }
