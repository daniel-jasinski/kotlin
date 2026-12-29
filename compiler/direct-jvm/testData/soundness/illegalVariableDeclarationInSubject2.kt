// K2: illegal variable declaration in 'when' subject: delegated property. Must be a simple 'val' with an initializer.
fun f(x: Any) = when (val y by lazy { x }) { is Int -> 1; else -> 2 }
