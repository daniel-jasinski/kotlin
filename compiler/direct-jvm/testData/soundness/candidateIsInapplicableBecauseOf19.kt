// K2: candidate 'fun invoke(p1: Byte): Byte' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Byte.() -> Byte'.
fun f(b: Byte.() -> Byte) = 1.b()
