// K2: extension or contextual function type cannot be used as an upper bound.
fun <T : String.() -> Unit> f(x: T) {}
