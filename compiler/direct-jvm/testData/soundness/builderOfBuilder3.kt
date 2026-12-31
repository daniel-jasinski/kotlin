// K2: cannot infer type for type parameter 'V'. Specify it explicitly. cannot infer type for type parameter 'T'. Specify it explicitly. cannot infer type for type par
import kotlin.reflect.typeOf
fun box() = buildMap { listOf(1).forEach { x -> x.let { put("q", emptyList()) } } }.t()
inline fun <reified V> Map<String, V>.t() = typeOf<V>().toString() + this
