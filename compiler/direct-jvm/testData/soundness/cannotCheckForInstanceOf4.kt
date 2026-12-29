// K2: cannot check for instance of erased type 'suspend () -> Unit'.
fun f(x: () -> Unit) = x is (suspend () -> Unit)
