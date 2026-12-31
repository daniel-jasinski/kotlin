package forms.nf2
interface Od<T>: Iterable<T>
fun <T : Any> k(a: Od<out T?>, b: Od<out T?>) = listOf(a, b)
fun <T : Any> k2(a: Od<out T?>, b: Od<out T?>): List<Od<out T?>> = listOf(a, b)
