// K2: assignment type mismatch: actual type is '() -> Unit', but 'suspend () -> Unit' was expected.
var p: suspend () -> Unit = {}
fun f(g: () -> Unit) { p = g }
