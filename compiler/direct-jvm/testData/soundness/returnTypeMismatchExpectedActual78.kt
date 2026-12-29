// K2: return type mismatch: expected '() -> Boolean', actual 'KFunction1<Int, Boolean>'.
fun t(x: Int = 1) = true
fun <T> id(x: T) = x
fun f(): () -> Boolean = id(::t)
