// K2: argument type mismatch: actual type is '() -> Unit', but 'suspend () -> Unit' was expected.
fun t(f: suspend () -> Unit) {}
fun f(g: () -> Unit) { t(if (1 < 2) g else g); t(g ?: g); t({ }.let { it }) }
