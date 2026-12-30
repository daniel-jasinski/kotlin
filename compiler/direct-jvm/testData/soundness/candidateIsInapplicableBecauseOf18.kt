// K2: candidate 'fun Long.invoke(): Int' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Int'.
class A { operator fun Long.invoke() = 1 }
fun A.f() = 1()
