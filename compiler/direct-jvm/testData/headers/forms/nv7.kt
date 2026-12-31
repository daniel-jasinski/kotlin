package forms.nv7
class R
fun R.rx(b: R.(b: Int) -> R): Int = TODO()
fun R.rx(b: (Int, Int) -> R): Long = TODO()
fun R.t() = rx { r, b -> this }
fun R.t2() = rx { r -> this }
