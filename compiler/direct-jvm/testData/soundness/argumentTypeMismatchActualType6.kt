// K2: argument type mismatch: actual type is 'suspend () -> Int', but 'suspend () -> Unit' was expected.
fun t(f: suspend () -> Unit) {}
fun f(g: () -> Int) { t(g) }
