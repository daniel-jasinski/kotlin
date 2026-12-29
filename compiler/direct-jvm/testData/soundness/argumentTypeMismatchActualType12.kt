// K2: argument type mismatch: actual type is 'T (of fun <T : (() -> Unit)?> f)', but 'suspend () -> Unit' was expected.
fun t(f: suspend () -> Unit) {}
fun <T : (() -> Unit)?> f(g: T) { t(g) }
