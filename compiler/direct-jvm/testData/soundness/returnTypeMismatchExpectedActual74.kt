// K2: return type mismatch: expected '() -> Unit', actual 'KFunction0<Boolean>'.
fun t() = true
fun f(): () -> Unit = try { ::t } finally { }
