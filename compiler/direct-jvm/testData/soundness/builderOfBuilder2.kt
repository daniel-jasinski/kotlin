// K2: cannot infer type for type parameter 'V'. Specify it explicitly. cannot infer type for type parameter 'V'. Specify it explicitly.
import kotlin.reflect.typeOf
fun box() = buildMap { 1.let { get("q") } }.t()
inline fun <reified V> Map<String, V>.t() = typeOf<V>().toString() + this
