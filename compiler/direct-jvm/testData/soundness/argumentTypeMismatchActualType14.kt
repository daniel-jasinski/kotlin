// K2: argument type mismatch: actual type is 'suspend (String) -> Unit', but 'suspend (Int) -> Unit' was expected.
fun t(f: suspend (Int) -> Unit) {}
fun f(g: (String) -> Unit) { t(g) }
