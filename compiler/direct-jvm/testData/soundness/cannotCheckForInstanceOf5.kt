// K2: cannot check for instance of erased type '() -> Unit'.
fun f(x: suspend () -> Unit) = x is (() -> Unit)
