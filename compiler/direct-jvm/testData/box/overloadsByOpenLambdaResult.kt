// WITH_STDLIB
// The function that the result of a lambda chooses decides what the lambda leaves open.
class Source {
    fun <T> all(): List<T> = listOf("x" as T)
    fun <T> some(): Sequence<T> = sequenceOf("y" as T)
    fun <T> none(): T? = null
}
fun <T> lists(l: List<Source>, s: Source): List<T> = s.all<T>() + l.flatMap { it.all() }
fun sequences(l: List<Source>): List<String> = l.flatMap { x -> x.some() }
fun nulls(l: List<Source>): List<String?> = l.flatMap { x -> listOf(x.none()) }
fun indexed(l: List<Source>): List<Any> = l.flatMapIndexed { i, x -> if (i == 0) x.all() else listOf(i) }

fun box(): String {
    val two = listOf(Source(), Source())
    val all = listOf(lists<String>(two, Source()), sequences(two), nulls(two), indexed(two)).toString()
    return if (all == "[[x, x, x], [y, y], [null, null], [x, 1]]") "OK" else all
}
