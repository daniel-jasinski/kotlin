// K2: argument type mismatch: actual type is '(() -> Unit)?', but 'suspend () -> Unit' was expected.
fun t(f: suspend () -> Unit) {}
class Q { var g: (() -> Unit)? = null; fun f() { if (g != null) t(g) } }
