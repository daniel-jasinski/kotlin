// K2: 'when' expression must be exhaustive. Add the 'is A' branch or an 'else' branch.
sealed interface I; class A(val n: Int) : I; class B : I
fun f(x: I) = when (x) { is A if x.n > 1 -> x.n; is B -> 2 }
