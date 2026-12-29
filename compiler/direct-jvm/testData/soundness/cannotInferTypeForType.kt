// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
fun <T : suspend () -> Unit> t(f: T) {}
fun f(g: () -> Unit) { t(g) }
