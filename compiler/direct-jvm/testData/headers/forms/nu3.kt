package forms.nu3
class R { fun c() = 1; fun res(h: (Int) -> Unit) = this }
fun <A : Any> R.rx(b: R.((A) -> Unit, (Throwable) -> Unit) -> R): List<A> = TODO()
fun <A : Any> R.rx(b: R.((A) -> Unit) -> R): List<A> = TODO()
fun R.t(): List<String> = rx { s, f -> res { s("") ; f(Exception()) } }
fun R.t2(): List<String> = rx { s -> res { s("") } }
fun R.t3(): List<String> = rx { res { } }
