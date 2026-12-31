package forms.nb5
interface Od<T>: Iterable<T>
fun <T : Any> h(a: Od<out T?>, o: Array<out Od<out T?>>): List<Iterable<T?>> = listOf(a) + o
