package forms.nj8
private inline val Int.a: Int get() = this + 1
internal inline fun c() = 1.a
fun d() = c()
