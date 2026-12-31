package forms.nf5
interface Od<T>: Iterable<T>
class O<T>(val o: List<Iterable<T>>)
fun i2(a: Od<out String>, b: Od<out String>) = O(listOf(a, b))
