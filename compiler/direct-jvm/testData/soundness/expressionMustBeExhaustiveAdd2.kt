// K2: 'when' expression must be exhaustive. Add the 'false' branch or an 'else' branch.
fun f(e: Boolean) { val x = run { when (e) { true -> 1 } } }
