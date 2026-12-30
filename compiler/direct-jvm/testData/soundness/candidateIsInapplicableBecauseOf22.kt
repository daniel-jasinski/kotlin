// K2: candidate 'fun invoke(p1: Long): Long' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Long.() -> Long'.
fun f(b: Long.() -> Long, q: Boolean) = (if (q) 1 else 2).b()
