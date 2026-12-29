// K2: candidate 'val <T, U : T> Pr<T, U>.p: T?' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Pr<String, Any>'.
class Pr<A, B>
val <T, U : T> Pr<T, U>.p: T? get() = null
fun f(b: Pr<String, Any>) = b.p
