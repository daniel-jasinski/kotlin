package forms.na5
interface Ch<T> { suspend fun send(x: T) }
private suspend inline fun <reified T> rd(r: Any, c: (T) -> Unit) { val v = r as? T ?: return; c(v) }
internal suspend inline fun <reified T> Ch<T>.ev(r: Any) { rd<T>(r) { send(it) } }
suspend fun f(c: Ch<Int>) { c.ev(1) }
