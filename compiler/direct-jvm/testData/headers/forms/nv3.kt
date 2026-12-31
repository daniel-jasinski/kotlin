package forms.nv3
class R
fun R.rx(b: R.(b: Int) -> R): Int = TODO()
fun R.rx(b: R.() -> R): Int = TODO()
fun R.t() = rx { s -> this }
