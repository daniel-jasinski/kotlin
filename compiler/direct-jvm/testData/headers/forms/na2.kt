package forms.na2
class O<T, R>(val o: List<Iterable<T?>>, val n: String?, val h: String?, val t: (List<T>) -> R)
interface Od<T>: Iterable<T>
fun <T : Any> f(a: Od<out T?>, b: Od<out T?>, vararg o: Od<out T?>, n: String? = null, h: String? = null): O<T, T?> {
    return O(listOf(a, b) + o, n, h) { it.lastOrNull() }
}
