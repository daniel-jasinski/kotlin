// K2: argument type mismatch: actual type is '(() -> Unit)?', but 'suspend () -> Unit' was expected.
fun t(f: suspend () -> Unit) {}
fun f(g: (() -> Unit)?) { t(g) }
