// K2: initializer type mismatch: expected 'suspend () -> Unit', actual '() -> Unit'.
fun f(g: () -> Unit) { val x: suspend () -> Unit = g }
