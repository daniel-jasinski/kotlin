// The code of an inline function comes from a class file of K2.
// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
import kotlin.reflect.KType
import kotlin.reflect.typeOf

inline fun <R> catching(body: () -> R, failed: (Throwable) -> R): R = try { body() } catch (e: RuntimeException) { failed(e) }
inline fun <R> finishing(body: () -> R, last: () -> Unit): R = try { body() } finally { last() }
inline fun <reified T> castTo(x: Any?) = x as T
inline fun <T> ignore(x: T) {}
fun <T> count(x: T) = 1
class Described(val name: String?, val type: KType)
inline fun <reified T> describe() = Described(T::class.simpleName, typeOf<List<T?>>())

// MODULE: main(lib)
// FILE: main.kt
import kotlin.reflect.typeOf

class Resource(val log: StringBuilder) : AutoCloseable { override fun close() { log.append("close ") } }
class Numbers : Iterator<Int> by listOf(1).iterator()

// The JVM takes the first block that fits, so that one in a lambda has to come before the one around it.
fun order(): String {
    val inner = catching({ try { throw IllegalStateException("1") } catch (e: IllegalStateException) { throw RuntimeException("2") } }) { it.message!! }
    if (inner != "2") return "catch in a catch: $inner"
    val log = StringBuilder()
    val last = finishing({ try { throw RuntimeException() } catch (e: RuntimeException) { log.append("inner "); "value" } finally { log.append("own ") } }) { log.append("outer") }
    if (last != "value" || log.toString() != "inner own outer") return "finally: $last $log"
    val used = Resource(log).use { try { error("x") } catch (e: IllegalStateException) { "used" } }
    if (used != "used") return "use: $used"
    val result = runCatching { runCatching { throw Error("1") }.getOrElse { throw Error("2") } }
    if (result.exceptionOrNull()?.message != "2") return "runCatching: $result"
    val locked = synchronized(log) { try { error("x") } catch (e: IllegalStateException) { "locked" } }
    return if (locked == "locked") "" else "synchronized: $locked"
}

// Java has one interface for the collections that Kotlin tells apart, and none for the arity of a function.
fun casts(): String {
    try {
        castTo<MutableIterator<Int>>(Numbers())
        return "cast to a mutable collection"
    } catch (e: ClassCastException) {
    }
    try {
        castTo<(Int) -> Int>({ 1 })
        return "cast to a function"
    } catch (e: ClassCastException) {
    }
    return if (castTo<(Int) -> Int>({ x: Int -> x + 1 })(1) == 2) "" else "function"
}

// The object that a function gives for a number goes to generic code as it is.
fun boxes(): String {
    @Suppress("UNCHECKED_CAST") val nothing = { null } as () -> Int
    ignore(nothing())
    return if (count(nothing()) == 1) "" else "count"
}

fun types(): String {
    val d = describe<Map<String, Int>>()
    return if (d.name == "Map" && d.type == typeOf<List<Map<String, Int>?>>()) "" else "type: ${d.name} ${d.type}"
}

fun box(): String = (order() + casts() + boxes() + types()).ifEmpty { "OK" }
