// K2: candidate 'val <T : Any> Pr<out T, MutableList<T>>.p: T?' is inapplicable because of a receiver type mismatch. Actual receiver type is 'P...
class Pr<A, B>
val <T : Any> Pr<out T, MutableList<T>>.p: T? get() = null
fun f(b: Pr<String?, MutableList<Any>>) = b.p
