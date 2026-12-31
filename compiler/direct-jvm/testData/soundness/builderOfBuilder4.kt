// K2: argument type mismatch: actual type is 'Int', but 'Unit' was expected.
import kotlin.reflect.typeOf
fun box() = buildMap { listOf(1).forEach { x -> x.let { y -> if (y > 0) getOrPut("q") { y } else put("q", y) } } }.t()
inline fun <reified V> Map<String, V>.t() = typeOf<V>().toString() + this
