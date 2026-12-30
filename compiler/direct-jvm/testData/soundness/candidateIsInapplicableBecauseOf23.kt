// K2: candidate 'var Long.p: Long' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Int'.
var Long.p: Long
 get() = 1L
 set(v) {}
fun f() { 1.p += 1 }
