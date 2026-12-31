package forms.nb3
fun <T : Any> f(a: Iterable<out T?>, o: Array<out Iterable<out T?>>): List<Iterable<T?>> = listOf(a) + o
