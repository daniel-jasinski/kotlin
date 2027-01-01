// WITH_STDLIB
import kotlin.reflect.KProperty

// The type of a variable decides that of its delegate through the extensions that read and write it.

interface State<out T> { val value: T }
interface MutableState<T> : State<T> { override var value: T }
interface Policy<T> { fun same(a: T, b: T): Boolean }

class Cell<T>(override var value: T, val policy: Policy<T>?) : MutableState<T>

fun <T> state(value: T, policy: Policy<T>? = null): MutableState<T> = Cell(value, policy)
fun <T> never(): Policy<T> = object : Policy<T> { override fun same(a: T, b: T) = false }

operator fun <T> State<T>.getValue(self: Any?, property: KProperty<*>): T = value
operator fun <T> MutableState<T>.setValue(self: Any?, property: KProperty<*>, value: T) { this.value = value }

class Holder {
    var name: String? by state(null)
    var other: String? by state(null, never())
    var any: Any by state("any")
    var list: List<Any> by state(listOf("a"))
    val read: CharSequence? by state(null)
}

var top: Int? by state(null)

class Box<T> { var content: T? by state(null) }

fun box(): String {
    val h = Holder()
    if (h.name != null || h.other != null || h.read != null) return "nulls"
    h.name = "O"
    h.other = "K"
    h.any = 1
    h.list = h.list + 2
    if (h.any != 1 || h.list != listOf("a", 2)) return "values ${h.any} ${h.list}"
    top = 5
    if (top != 5) return "top $top"
    val b = Box<String>()
    b.content = "content"
    if (b.content?.length != 7) return "box"
    var local: Long? by state(null)
    local = 7
    if (local != 7L) return "local $local"
    return h.name!! + h.other
}
