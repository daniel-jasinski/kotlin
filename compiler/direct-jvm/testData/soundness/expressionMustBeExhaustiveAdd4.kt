// K2: 'when' expression must be exhaustive. Add the 'A', 'C' branches or an 'else' branch.
enum class E { A, B, C }
fun f(x: E, y: Boolean) { when (x) { E.A if y -> println(1); E.B -> println(2) } }
