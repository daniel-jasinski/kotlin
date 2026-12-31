// K2: candidate 'fun MutableList<Any>.b(): Int' is inapplicable because of a receiver type mismatch. Actual receive
fun MutableList<Any>.b() = 1
fun f(c: MutableList<in Any>) = c.b()
