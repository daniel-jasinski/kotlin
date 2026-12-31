package forms.nk17
fun <T> f(g: ((T) -> Int)?) = g ?: { it.hashCode() }
