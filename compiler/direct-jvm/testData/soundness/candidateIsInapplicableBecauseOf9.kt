// K2: candidate 'val <T> Pr<T, T>.p: Int' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Pr<Int, String>'.
class Pr<A, B>
val <T> Pr<T, T>.p: Int get() = 1
fun f(b: Pr<Int, String>) = b.p
