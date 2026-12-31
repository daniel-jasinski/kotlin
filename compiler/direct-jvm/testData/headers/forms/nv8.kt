package forms.nv8
class R
fun R.rx(b: R.(R, Int) -> R): Int = TODO()
fun R.rx(b: R.(R) -> R): Long = TODO()
fun R.t() = rx { r, b -> this }
fun R.t2() = rx { it }
