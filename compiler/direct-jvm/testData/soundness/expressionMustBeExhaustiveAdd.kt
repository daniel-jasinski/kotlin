// K2: 'when' expression must be exhaustive. Add the 'B' branch or an 'else' branch.
enum class E { A, B }
fun f(e: E) { val x = run { when (e) { E.A -> 1 } } }
