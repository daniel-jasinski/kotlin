// K2: return type mismatch: expected 'suspend () -> Unit', actual '() -> Unit'.
fun f(): suspend () -> Unit { val g: () -> Unit = {}; return g }
