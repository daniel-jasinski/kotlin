package forms.nu4
class R { fun c() = 1; fun res(h: (Int) -> Unit) = this }
fun R.rx(b: R.(a: () -> Unit, b: (Throwable) -> Unit) -> R): Int = TODO()
fun R.rx(b: R.(a: () -> Unit) -> R): Int = TODO()
fun R.t() = rx { s, f -> res { s() ; f(Exception()) } }
fun R.t2() = rx { s -> res { s() } }
