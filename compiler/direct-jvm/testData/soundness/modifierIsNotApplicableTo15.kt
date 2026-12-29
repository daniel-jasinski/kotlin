// K2: 'operator' modifier is not applicable to function: must have no value parameters.
class R { operator fun iterator() = this; operator fun hasNext() = false; fun next(x: Int = 1) = 1; operator fun next(vararg s: String) = 1; operator fun next(vararg s: Int) = 1 }
fun t() { for (i in R()) { } }
