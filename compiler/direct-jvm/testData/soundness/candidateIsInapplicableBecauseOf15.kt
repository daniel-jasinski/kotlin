// K2: candidate 'val <T : Enum<T>> Class<T>.p: T?' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Class<*>'.
class Pr<A, B>
val <T : Enum<T>> Class<T>.p: T? get() = null
fun f(b: Class<*>) = b.p
