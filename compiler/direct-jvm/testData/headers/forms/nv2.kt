package forms.nv2
class R
fun R.rx(b: (a: Int, b: Int) -> R): Int = TODO()
fun R.rx(b: (a: Int) -> R): Int = TODO()
fun R.t() = rx { s, f -> this }
fun R.t2() = rx { s -> this }
