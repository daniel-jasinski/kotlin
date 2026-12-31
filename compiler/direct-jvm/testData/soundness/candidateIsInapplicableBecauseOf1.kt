// K2: candidate 'fun Class<Any>.a(): Int' is inapplicable because of a receiver type mismatch. Actual receiver type
fun Class<Any>.a() = 1
fun f(c: Class<in Any>) = c.a()
fun g(c: Class<in String>) = c.a()
