package forms.nc13
interface Od<T>: Iterable<T>
class O<T, R>(val o: List<Iterable<T?>>, val t: (List<T>) -> R)
fun <T : Any> i(a: Od<out T?>, b: Od<out T?>, o: Array<out Od<out T?>>): O<T, T?> { return O(listOf(a) + o) { it.lastOrNull() } }
