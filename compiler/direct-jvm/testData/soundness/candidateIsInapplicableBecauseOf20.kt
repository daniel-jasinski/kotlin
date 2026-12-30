// K2: candidate 'fun invoke(p1: UInt): UInt' is inapplicable because of a receiver type mismatch. Actual receiver type is 'UInt.() -> UInt'.
fun f(b: UInt.() -> UInt) = 1.b()
