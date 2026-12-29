// WITH_STDLIB
fun <T> pick(x: T) = "one"
fun <T> pick(x: Collection<T>) = "all"
fun <T> filled(x: T, z: String = "z", y: Int = 1) = "two"
fun <T> filled(x: T, y: Int = 1) = "one"
fun exact(x: List<Int>) = "exact"
fun <T> exact(x: Collection<T>) = "any"

class Holder {
    var list: MutableList<String> = mutableListOf()
    var items: List<String> = list
}
enum class Side { LEFT, RIGHT }
fun side(s: Side) = when (s) { Side.LEFT -> 1; @Suppress("UNUSED") Side.RIGHT -> 2 }

fun box(): String {
    val m = HashMap<Int, MutableList<Int>>()
    m.getOrPut(1, ::mutableListOf).add(2)
    val pair: Pair<Int, String>? = 1 to "x"
    val none: Pair<Int, String>? = null
    val set: (String, String) -> Set<String> = ::setOf
    // `+` gives a List, so only `+=` itself fits the first. The second is a variable of that type.
    val h = Holder()
    h.list += "a"
    h.items += "b"
    val results = "$m ${pair?.let(::mapOf) ?: emptyMap()} ${none?.let(::mapOf) ?: emptyMap()} ${listOf(listOf(1)).map(::pick)} ${listOf(1).map(::pick)} " +
        "${listOf(1).map(::filled)} ${listOf(listOf(1)).map(::exact)} ${set("a", "b")} ${h.list} ${h.items} ${side(Side.RIGHT)}"
    return if (results == "{1=[2]} {1=x} {} [all] [one] [one] [exact] [a, b] [a] [a, b] 2") "OK" else results
}
