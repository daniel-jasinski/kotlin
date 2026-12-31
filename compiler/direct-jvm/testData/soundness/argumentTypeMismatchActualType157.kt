// K2: argument type mismatch: actual type is 'R.(Int, ??? (Unknown type for value parameter b)) -> R', but 'R.(Int)
class R
fun R.rx(b: R.(b: Int) -> R): Int = TODO()
fun R.t() = rx { r, b -> r }
