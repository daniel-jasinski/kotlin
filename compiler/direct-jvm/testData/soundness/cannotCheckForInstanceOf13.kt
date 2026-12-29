// K2: cannot check for instance of erased type 'MutableList<Int>'.
fun f(a: MutableList<out Int>) = a is MutableList<Int>
