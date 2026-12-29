// K2: argument type mismatch: actual type is 'Runnable', but 'suspend () -> Unit' was expected.
fun t(f: suspend () -> Unit) {}
fun f(g: suspend () -> Unit, h: Any) { t(g); if (h is Runnable) t(h) }
