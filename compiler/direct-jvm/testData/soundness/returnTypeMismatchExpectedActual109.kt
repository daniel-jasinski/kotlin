// K2: return type mismatch: expected 'String', actual 'String?'.
class P(val v: Any?) { @Suppress("UNCHECKED_CAST") fun <T> getValueAs(): T = v as T }
class E<T>(val m: (P?, Int) -> T)
val e: E<String> = E(m = { p, _ -> when { p?.v == null -> ""; p?.getValueAs<String>() != null -> p.getValueAs<String>(); else -> p?.getValueAs() } })
fun main() { println(e.m(P("x"), 1)) }
