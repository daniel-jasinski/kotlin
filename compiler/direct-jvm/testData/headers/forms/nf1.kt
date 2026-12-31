package forms.nf1
interface Od<T>: Iterable<T>
fun <T : Any> j(a: Od<out T?>, b: Od<out T?>): List<Iterable<T?>> = listOf(a, b)
