package forms.na6
private inline fun <reified T> rd(r: Any, c: (T) -> Unit) { val v = r as? T ?: return; c(v) }
internal inline fun <reified T> MutableList<T>.ev(r: Any) { rd<T>(r) { add(it) } }
fun f(c: MutableList<Int>) { c.ev(1) }
