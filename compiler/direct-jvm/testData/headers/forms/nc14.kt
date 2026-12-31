package forms.nc14
interface Od<T>: Iterable<T>
class O<T, R>(val o: List<Iterable<T?>>, val t: (List<T>) -> R)
fun <T : Any> i(a: Od<out T?>, b: Od<out T?>, vararg o: Od<out T?>): O<T, T?> = O(listOf(a) + o) { it.lastOrNull() }
