// K2: cannot infer type for type parameter 'T'. Specify it explicitly.
class P(val v: Any?) { @Suppress("UNCHECKED_CAST") fun <T> getValueAs(): T = v as T }
fun main() { val p: P? = P("b"); val u = p?.getValueAs(); println(u) }
