package forms.fi1
fun interface CP<T> { fun g(): T? }
data class V(val value: String)
object CF { fun b(c: CP<String>) = 1; fun b(c: () -> String) = 2; fun b(c: String) = 3 }
fun f(r: () -> V?) = CF.b(CP { r()?.value })
