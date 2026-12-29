// K2: cannot check for instance of erased type 'suspend () -> Unit'.
fun f(x: suspend () -> Any) = x is (suspend () -> Unit)
