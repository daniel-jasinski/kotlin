// K2: cannot check for instance of erased type 'MutableList<Any?>'.
fun f(a: MutableList<*>) = a is MutableList<Any?>
