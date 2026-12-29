// K2: return type mismatch: expected 'List<() -> Unit>', actual 'List<KFunction0<Boolean>>'.
fun t() = true
fun f(): List<() -> Unit> = listOf(::t)
