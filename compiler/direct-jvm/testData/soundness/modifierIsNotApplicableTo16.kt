// K2: 'operator' modifier is not applicable to function: illegal function name.
class C(val x: Int)
operator fun Int.C(y: Int) = 1
fun t() = 1 C 2
