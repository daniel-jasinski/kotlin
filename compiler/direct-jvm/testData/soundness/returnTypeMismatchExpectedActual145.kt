// K2: return type mismatch: expected 'List<Iterable<T? (of fun <T : Any> h)>>', actual 'List<Any?>'.
interface Od<T>: Iterable<T>
fun <T : Any> f(a: Od<out T?>, o: List<Od<out T?>>): List<Iterable<T?>> = listOf(a, a)
fun <T : Any> g(a: Od<out T?>, o: List<Od<out T?>>): List<Iterable<T?>> = o
fun <T : Any> h(a: Od<out T?>, o: List<Od<out T?>>): List<Iterable<T?>> = listOf(a) + a
