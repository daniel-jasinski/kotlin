// WITH_STDLIB

import kotlin.reflect.KFunction0

fun plain() {}
suspend fun none() {}
suspend fun one(i: Int) {}

open class Implements : suspend () -> Unit { override suspend fun invoke() {} }
class Inherits : Implements()

fun converted(f: suspend () -> Unit): Any = f
fun differ(g: () -> Unit): List<Any> {
    val all = ArrayList<Any>()
    fun add(f: suspend () -> Unit) { all.add(f) }
    add(g)
    add(g)
    return all
}

inline fun convertInline(noinline g: () -> Unit): Any = converted(g)

fun kind(x: Any?): String = "" +
        (if (x as? suspend () -> Unit != null) 1 else 0) +
        (if (x as? suspend (Int) -> Unit != null) 1 else 0) +
        (if (x is KFunction0<*>) 1 else 0)

// Two references in a suspend function, whose own state class takes the first number.
suspend fun names() { (::none)(); (::none)() }

fun box(): String {
    val g = {}
    val values = listOf(null, 1, ::plain, ::none, ::one, g, suspend { }, converted(g), converted(::plain), convertInline(g), Implements(), Inherits())
    val kinds = values.joinToString(" ") { kind(it) }
    if (kinds != "000 000 001 101 011 000 100 101 100 101 100 100") return "Fail: $kinds"
    if (converted(::plain) != converted(::plain)) return "Fail: references to one function differ"
    val (a, b) = differ(g)
    if (a == b) return "Fail: two conversions of one function are equal"
    return try {
        g as suspend () -> Unit
        "Fail: cast"
    } catch (e: ClassCastException) {
        "OK"
    }
}
