// K2: argument type mismatch: actual type is '() -> Unit', but 'suspend () -> Unit' was expected.
fun <T> t(f: T) {}
fun f(g: () -> Unit) { t<suspend () -> Unit>(g) }
