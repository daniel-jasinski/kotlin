package forms.nv1
class R
fun R.rx(b: R.(a: Int, b: Int) -> R): Int = TODO()
fun R.rx(b: R.(a: Int) -> R): Int = TODO()
fun R.t() = rx { s, f -> this }
fun R.t2() = rx { s -> this }
