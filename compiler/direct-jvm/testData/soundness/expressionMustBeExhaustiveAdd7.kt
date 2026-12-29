// K2: 'when' expression must be exhaustive. Add the 'B' branch or an 'else' branch.
enum class E { A, @Deprecated("", level = DeprecationLevel.HIDDEN) B }
fun f(e: E) = when (e) { E.A -> 1 }
