// WITH_STDLIB
typealias Groups<T> = Map<T, List<T>>
typealias Sink<T> = (T) -> Unit
typealias Both<T, R> = Map<T, R>

fun size(g: Groups<*>) = g.values.sumOf { it.size }
fun first(g: Groups<out Any>): Any = g.values.first().first()
fun feed(s: Sink<in Int>) = s(3)
fun keys(b: Both<out CharSequence, *>) = b.keys.sumOf { it.length }

// A member with the same name that super cannot reach is no obstacle.
interface Lower { fun lower(x: Int): String }
interface ClassLower : Lower {
    fun lower(x: String): String
    override fun lower(x: Int) = "int$x"
}
class Both2 : ClassLower {
    override fun lower(x: Int) = super.lower(x + 1)
    override fun lower(x: String) = x
}

// An abstract member of the class hides the one that an interface has from Any.
abstract class Strict { abstract override fun hashCode(): Int }
interface Marker
abstract class Marked : Strict(), Marker
class Real : Marked() { override fun hashCode() = 7 }

// The reference says what the type argument is.
inline fun <reified T> Collection<*>.only(p: (T) -> Boolean): List<T> = filterIsInstance<T>().filter(p)
class Item(val good: Boolean, val rank: Int)

fun box(): String {
    var fed = 0
    feed { fed = it }
    val real: Any = Real()
    val items = listOf(1, Item(true, 2), Item(false, 3), Item(true, 1))
    val all = "${size(mapOf(1 to listOf(1, 2)))} ${first(mapOf("a" to listOf("b")))} $fed ${keys(mapOf("abc" to 1))} " +
        "${Both2().lower(1)} ${real.hashCode()} ${items.only(Item::good).sortedWith(compareBy(Item::rank)).map { it.rank }}"
    return if (all == "2 b 3 3 int2 7 [1, 2]") "OK" else all
}
