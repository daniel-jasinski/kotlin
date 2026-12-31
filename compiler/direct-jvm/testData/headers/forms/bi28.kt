package forms.bi28
fun <T> a(b: Boolean, n: List<T>, x: T) = if (b) n else buildList { add(x) }
