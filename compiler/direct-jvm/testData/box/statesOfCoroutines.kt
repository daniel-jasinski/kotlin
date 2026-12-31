// WITH_STDLIB
// What a coroutine keeps has the type that all ways to the suspension agree on, and an object is made only after its arguments are there.
import kotlin.coroutines.*

open class Base { fun name() = this::class.simpleName }
class Left : Base()
class Right : Base()
class Pair2(val a: Any?, val b: Any?)

var next: Continuation<Unit>? = null
suspend fun pause() = suspendCoroutine<Unit> { next = it }
suspend fun <T> later(x: T): T { pause(); return x }

suspend fun branches(left: Boolean): String {
    val x = if (left) Left() else Right()
    pause()
    return "${x.name()}"
}

suspend fun reassigned(right: Boolean): String {
    var x: Base = Left()
    if (right) x = Right()
    val list = listOf(x)
    pause()
    return "${x.name()}${list.size}"
}

suspend fun nested(both: Boolean): String {
    val p = Pair2(later(1), if (both) later(2) else Pair2(3L, later(4.0)))
    return "${p.a},${(p.b as? Pair2)?.let { "${it.a},${it.b}" } ?: p.b}"
}

suspend fun wide(n: Int): String {
    var l = 1L
    var d = 0.5
    var last: String? = null
    for (i in 0 until n) {
        val c = 'a' + i
        val even = i % 2 == 0
        if (even) pause()
        l = l * 10 + i
        d += later(d)
        last = (last ?: "") + if (even) c else c.uppercaseChar()
    }
    return "$l $d $last"
}

suspend fun guarded(fail: Boolean): String {
    var seen = ""
    try {
        val before = later("a")
        if (fail) throw IllegalStateException(later("b"))
        seen += before
    } catch (e: IllegalStateException) {
        seen += later(e.message)
    } finally {
        pause()
        seen += "f"
    }
    return seen
}

suspend fun tail(x: Int): Int = if (x > 0) later(x) else x
suspend fun unit(log: StringBuilder) { log.append("u"); pause() }

fun run(block: suspend () -> Any?): Any? {
    var result: Result<Any?>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
    while (next != null) { val c = next!!; next = null; c.resume(Unit) }
    return result!!.getOrThrow()
}

fun box(): String {
    val log = StringBuilder()
    val found = listOf(
        run { branches(true) }, run { branches(false) }, run { reassigned(true) }, run { reassigned(false) },
        run { nested(true) }, run { nested(false) }, run { wide(3) }, run { guarded(true) }, run { guarded(false) },
        run { tail(5) }, run { tail(-5) }, run { unit(log); log.toString() },
    )
    val wanted = listOf("Left", "Right", "Right1", "Left1", "1,2", "1,3,4.0", "1012 4.0 aBc", "bf", "af", 5, -5, "u")
    return if (found == wanted) "OK" else "$found"
}
