// K2: candidate 'val <T : CharSequence> Bx<T>.p: Int' is inapplicable because of a receiver type mismatch. Actual receiver type is 'Bx<Int>'.
class Bx<T>(val v: T)
val <T : CharSequence> Bx<T>.p: Int get() = 1
fun f(b: Bx<Int>) = b.p
