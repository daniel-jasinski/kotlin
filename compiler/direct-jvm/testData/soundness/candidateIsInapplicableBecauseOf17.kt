// K2: candidate 'fun Long.g(): Int' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Int'.
fun Long.g() = 1
fun f() = 1.g()
