// K2: return type mismatch: expected 'List<() -> Boolean>', actual 'List<KFunction1<Int, Boolean>>'.
fun t(x: Int = 1) = true
fun f(): List<() -> Boolean> = listOf(::t)
