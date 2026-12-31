// K2: overload resolution ambiguity between candidates:
class R
fun R.rx(b: R.(b: Int) -> R): Int = TODO()
fun R.rx(b: R.() -> R): Int = TODO()
fun R.t() = rx { this }
