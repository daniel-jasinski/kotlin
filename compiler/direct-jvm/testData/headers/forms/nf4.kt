package forms.nf4
interface Od<T>: Iterable<T>
class O<T>(val o: List<Iterable<T?>>)
fun <T : Any> i(a: Od<out T?>, b: Od<out T?>) = O(listOf(a, b))
fun i2(a: Od<out String?>, b: Od<out String?>) = O(listOf(a, b))
