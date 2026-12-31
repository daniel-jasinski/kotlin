package forms.nc15
interface Od<T>: Iterable<T>
class O<T, R>(val o: List<Iterable<T?>>, val t: (List<T>) -> R)
fun <T : Any> i(a: Od<out T?>, b: Od<out T?>) = O(listOf(a, b)) { it.lastOrNull() }
fun <T : Any> j(a: Od<out T?>, b: Od<out T?>): List<Iterable<T?>> = listOf(a, b)
fun <T : Any> k(a: Od<out T?>, b: Od<out T?>) = listOf(a, b)
