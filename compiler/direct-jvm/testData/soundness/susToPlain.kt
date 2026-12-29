// K2: argument type mismatch: actual type is 'suspend () -> Unit', but '() -> Unit' was expected.
fun h(f: () -> Unit) {}
fun f(x: suspend () -> Unit) { h(x) }
