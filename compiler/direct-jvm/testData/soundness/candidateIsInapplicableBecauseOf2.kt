// K2: candidate 'fun <T : Any> B<T>.g(): T' is inapplicable because of a receiver type mismatch. Actual receiver type is 'B<*>'.
class B<T>(val t: T)
fun <T : Any> B<T>.g(): T = t
fun f(b: B<*>) { b.g() }
