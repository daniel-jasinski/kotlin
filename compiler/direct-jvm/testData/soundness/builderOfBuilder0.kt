// K2: type argument for reified type parameter 'V' was inferred to the intersection of ['Comparable<*>' & 'Serializable']. Reification of an intersection type results
import kotlin.reflect.typeOf
fun box() = buildMap { listOf(1).forEach { x -> x.let { put("q", it) } }; put("b", "s") }.t()
inline fun <reified V> Map<String, V>.t() = typeOf<V>().toString() + this
