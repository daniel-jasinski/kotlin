package forms.i28
fun interface MF<T> { fun a(h: T): T }
fun <T> f(): MF<T> = { it }
fun <T : Any> g(): MF<List<T>>? = { it }
