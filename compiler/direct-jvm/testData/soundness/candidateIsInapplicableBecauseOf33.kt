// K2: candidate 'fun MutableList<Any>.b(): Int' is inapplicable because of a receiver type mismatch. Actual receive
fun List<MutableList<Any>>.a() = 1
fun MutableList<Any>.b() = 1
fun f(c: MutableList<in Any>) = c.b()
fun g(c: MutableList<in Any>?) = c?.b()
