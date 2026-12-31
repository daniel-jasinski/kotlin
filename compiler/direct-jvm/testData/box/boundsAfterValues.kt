// WITH_STDLIB
class Lists<T : Any>(val all: List<List<T>>)
class Maps<K, V : Any>(val all: List<Map<K, V>>) { operator fun get(k: K): V? = all.firstNotNullOfOrNull { it[k] } }
fun <T : Any> pick(a: T?, b: T?): T = a ?: b!!
fun <T> nothing(): T? = null

fun lists() = Lists(listOf(listOf(), listOf(1)))
fun maps() = Maps(listOf(mapOf(), mapOf("a" to 2)))

fun box(): String {
    val first: Lists<Int> = lists()
    val second: Maps<String, Int> = maps()
    val sum = first.all[1][0] + maps()["a"]!! + second["a"]!!
    if (sum != 5) return "sum $sum"
    val strings: Lists<String> = Lists(listOf(emptyList(), listOf("a")))
    if (strings.all.flatten().single().length != 1) return "strings"
    val long: Long = pick(nothing(), listOf(1).map { it + 1L }.firstOrNull())
    if (long != 2L) return "long $long"
    if (pick(nothing(), "abc").length != 3 || pick(1, nothing()) + 1 != 2) return "pick"
    return "OK"
}
