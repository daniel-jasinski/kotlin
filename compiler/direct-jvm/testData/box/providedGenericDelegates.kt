// WITH_STDLIB
import kotlin.reflect.KProperty

open class Element
class Node : Element()

// The type arguments come from the property, through the provider.
class Attribute<E : Element, T : Any>(val name: String) {
    private val values = HashMap<E, T?>()
    class Provider<E : Element, T : Any>(val copied: Boolean) {
        operator fun provideDelegate(self: Any?, p: KProperty<*>) = Attribute<E, T>(p.name + copied)
    }
    operator fun getValue(e: E, p: KProperty<*>): T? = values[e]
    operator fun setValue(e: E, p: KProperty<*>, v: T?) { values[e] = v }
}

fun <E : Element, T : Any> attribute(copied: Boolean): Attribute.Provider<E, T> = Attribute.Provider(copied)

var Node.title: String? by attribute(true)
var Node.size: Int? by attribute(false)

class Once<T>(val f: () -> T) { operator fun provideDelegate(self: Any?, p: KProperty<*>): Lazy<T> = lazyOf(f()) }
fun <T> once(f: () -> T): Once<T> = Once(f)
class C { val a: Number by once { 1 }; val b by once { "bb" } }

// The bound of T keeps null out of it, although the expected type has it.
fun <T : Any> nothing(): T? = null

fun box(): String {
    val node = Node()
    node.title = "t"
    node.size = 3
    val none: Int? = nothing()
    val all = "${node.title} ${node.size} ${Node().title} ${C().a} ${C().b.length} $none"
    return if (all == "t 3 null 1 2 null") "OK" else all
}
