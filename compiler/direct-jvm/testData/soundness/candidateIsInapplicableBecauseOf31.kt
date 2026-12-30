// K2: candidate 'val Long.p: () -> Long' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Int'.
val Long.p: () -> Long
 get() = { 1L }
fun f() = 1.p()
