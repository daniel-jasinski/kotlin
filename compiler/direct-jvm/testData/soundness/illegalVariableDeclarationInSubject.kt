// K2: illegal variable declaration in 'when' subject: var. Must be a simple 'val' with an initializer.
fun f(x: Any) = when (var y = x) { is Int -> 1; else -> 2 }
