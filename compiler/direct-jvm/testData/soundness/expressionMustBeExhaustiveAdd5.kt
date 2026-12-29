// K2: 'when' expression must be exhaustive. Add an 'else' branch.
fun f(x: Any): Int = when (x) { is String if x.length > 1 -> 1 }
