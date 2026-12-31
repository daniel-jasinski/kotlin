package forms.nb6
interface Od<T>: Iterable<T>
class O<T, R>(val o: List<Iterable<T?>>, val t: (List<T>) -> R)
fun <T : Any> h(a: Od<out T?>, o: Array<out Od<out T?>>) = O(listOf(a) + o) { it.lastOrNull() }
fun <T : Any> i(a: Od<out T?>, o: Array<out Od<out T?>>): O<T, T?> = O(listOf(a) + o) { it.lastOrNull() }
fun <T : Any> j(a: Od<out T?>, o: Array<out Od<out T?>>): O<T, T?> = O(listOf(a)) { it.lastOrNull() }
