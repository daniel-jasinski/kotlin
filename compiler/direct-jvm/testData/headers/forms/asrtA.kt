package forms.asrtA
class M<T>
fun <T> aT(a: T, c: (T) -> Boolean) {}
fun <T> aT(a: T, c: M<T>) {}
fun <T> aT(m: String, a: T, c: M<T>) {}
@JvmName("p") fun <T> aT(m: String, a: kotlin.reflect.KFunction0<T>, c: M<T>) {}
fun th(): M<() -> Unit> = M()
fun f() = aT("a", { println() }, th())
