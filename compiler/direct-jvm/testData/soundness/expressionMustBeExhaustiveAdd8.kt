// K2: 'when' expression must be exhaustive. Add the 'is Z' branch or an 'else' branch.
sealed interface S { interface X : S; interface Y : S; interface Z : S }
fun g(a: S): Int = if (a is S.X || a is S.Y) when (a) { is S.X -> 1; is S.Y -> 2 } else 3
