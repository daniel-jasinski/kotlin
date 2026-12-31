package forms.mj14
class M<I>(val v: I)
fun <T, R> w(h: MutableList<T>.() -> Unit, g: (T) -> R): R = TODO()
fun f() = w({ add("") }) { it.length }
fun g() = w({ add("") }) { x -> x.length + 1L }
