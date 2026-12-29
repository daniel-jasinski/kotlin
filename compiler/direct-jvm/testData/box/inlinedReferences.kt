// WITH_STDLIB
// A reference for an inline function becomes part of its code. The value it is bound to is still computed first, and once.
val log = StringBuilder()

class Item(val rank: Int, var name: String) {
    fun plus(x: Int) = rank + x
    fun all(l: List<Int>) = l.map(::plus) + l.map(this::plus)
    inner class Part { fun all(l: List<Int>) = l.map(this@Item::plus) }
    companion object { fun make(x: Int) = Item(x, "made") }
}
val Item.twice get() = rank * 2
object Loud { init { log.append("init ") }; fun same(x: Int) = x }

fun noisy(): Item { log.append("noisy "); return Item(1, "n") }
fun defaulted(x: Int, y: Int = 5, vararg z: Int) = x * y + z.size
inline fun tripled(x: Int) = x * 3
inline fun <T, R> T.each(crossinline a: (T) -> R, noinline b: (T) -> R, c: (T) -> R) = listOf(a(this), b(this), c(this))

fun box(): String {
    val l = listOf(1, 2)
    val items = listOf(Item(1, "a"), Item(2, "b"))
    var sum = 0
    fun add(x: Int) { sum += x }
    l.forEach(::add)
    val text = StringBuilder()
    listOf("x", "y").forEach(text::append)
    var changing = items[0]
    val bound = l.map { changing = items[1]; it }.map(changing::plus)
    emptyList<Int>().map(noisy()::plus)
    emptyList<Int>().map(Loud::same)
    val results = listOf(
        items.map(Item::rank), items.map(Item::name), items.map(Item::twice), l.map(::defaulted), l.map(::tripled), l.map(Item::make).map(Item::name),
        items[0].all(l), items[1].Part().all(l), items[0].each(Item::rank, Item::rank, Item::rank), l.fold(0, Int::plus), l.reduce(::maxOf),
        sum, text, bound, IntArray(2, ::tripled).toList(), items.groupBy(Item::rank, Item::name),
    ).joinToString(" ")
    val expected = "[1, 2] [a, b] [2, 4] [5, 10] [3, 6] [made, made] [2, 3, 2, 3] [3, 4] [1, 1, 1] 3 2 3 xy [3, 4] [0, 3] {1=[a], 2=[b]}"
    return if (results == expected && log.toString() == "noisy init ") "OK" else "$results $log"
}
