// K2: candidate 'val <T : Comparable<T>> List<T>.p: Int' is inapplicable because of a receiver type mismatch. Actual receiver type is 'List<Any>'.
val <T : Comparable<T>> List<T>.p: Int get() = 1
fun f(b: List<Any>) = b.p
