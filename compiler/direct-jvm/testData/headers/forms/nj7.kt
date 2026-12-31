package forms.nj7
private inline fun a(x: Int) = when (x) { 1 -> "a"; else -> error("") }
private inline fun b(x: Int) = a(x)
internal inline fun c() = b(2)
fun d() = c()
