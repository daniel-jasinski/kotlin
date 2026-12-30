// K2: candidate 'val Byte.p: Long' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Int'.
val Byte.p: Long
 get() = 1L
fun f() = 1.p
