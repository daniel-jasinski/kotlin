// K2: use of comma in 'when' condition with guard statement is not allowed.
sealed interface I; class A(val n: Int) : I; class B : I
fun f(x: I) = when (x) { is A, is B if x.hashCode() > 1 -> 1; else -> 2 }
