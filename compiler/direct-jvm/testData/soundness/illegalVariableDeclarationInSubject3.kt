// K2: illegal variable declaration in 'when' subject: variable without initializer. Must be a simple 'val' with an initializer.
fun f(x: Any) = when (val y: Any) { is Int -> 1; else -> 2 }
