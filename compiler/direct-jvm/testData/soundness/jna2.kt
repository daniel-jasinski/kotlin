// K2: return type mismatch: expected 'CharSequence', actual 'CharSequence?'.
fun <T> g(l: List<T>, x: T): T = x
fun f(l: List<out CharSequence?>): CharSequence = g(l, "")
