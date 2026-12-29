// K2: argument type mismatch: actual type is 'Array<() -> Unit>', but 'Array<out suspend () -> Unit>' was expected.
fun t(vararg f: suspend () -> Unit) {}
fun f(g: Array<() -> Unit>) { t(*g) }
