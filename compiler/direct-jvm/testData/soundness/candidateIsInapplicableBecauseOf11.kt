// K2: candidate 'val <T> Pr<T, in T>.p: Int' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Pr<Any, String>'.
class Pr<A, B>
val <T> Pr<T, in T>.p: Int get() = 1
fun f(b: Pr<String, Any>, c: Pr<Any, String>) = b.p + c.p
