// K2: guard statements are only allowed in 'when' with subject.
fun f(x: Any, y: Any?): Int = when { x is String if y is Int -> 1; else -> 2 }
