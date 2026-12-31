// WITH_STDLIB
// The state machine keeps the variables that the table of the method lists.
import kotlin.coroutines.*

suspend fun next(x: Int): Int = suspendCoroutine { it.resume(x + 1) }

suspend fun assignedLater(b: Boolean): Int {
    val x: Int
    val s: String
    next(1)
    if (b) { x = next(2); s = "a" } else { x = 3; s = "b" + next(1) }
    next(x)
    return x + s.length
}

/** The variables of a lambda end inside the code of the library. */
suspend fun insideLibraryCode(text: String): Int {
    val word = text.takeWhile { !it.isWhitespace() }
    val r = next(word.length)
    val at = text.indexOfFirst { ch -> val code = ch.code; code == 'b'.code }
    return next(r + at)
}

suspend fun sender(id: String, text: String, log: StringBuilder) {
    when {
        text.startsWith("/") -> send(id, "Unknown ${text.takeWhile { !it.isWhitespace() }}", log)
        else -> send(id, text, log)
    }
}

suspend fun send(id: String, text: String, log: StringBuilder) { log.append(id).append(':').append(text).append(';') }

suspend fun loop(limit: Int): Int {
    var i = 0
    while (true) {
        val y = next(i)
        if (y > limit) break
        i = y
        val z = next(y)
        if (z == 3) continue
        i += 0 * z
    }
    return i
}

suspend fun attempt(x: Int): String {
    val r: String
    try {
        val q = next(x)
        if (q > 3) throw IllegalStateException("e")
        r = "a$q"
    } catch (e: IllegalStateException) {
        val m = next(4)
        return "c$m" + e.message
    } finally {
        val f = next(9)
        if (f != 10) throw Error()
    }
    return r
}

/** Each branch ends in a call that returns what this function returns. */
suspend fun branches(x: Any?): Int = when (val y = x) {
    null -> next(1)
    is String -> { val l = y.length; next(l) }
    is Int -> next(y) + 1
    else -> { val (a, b) = Pair(next(1), 2); a + b }
}

suspend fun <T> last(b: suspend () -> T, c: Boolean, log: StringBuilder): T {
    val s = "q"
    if (c) { val z = "in"; log.append(z); return b() }
    log.append(s)
    return b()
}

fun box(): String {
    var result = "not finished"
    val log = StringBuilder()
    val job: suspend () -> String = {
        sender("i", "/who me", log)
        sender("i", "hello", log)
        listOf(
            assignedLater(true), assignedLater(false), insideLibraryCode("ab c"), loop(5), attempt(1), attempt(7),
            branches(null), branches("abc"), branches(4), branches(1L), last({ next(5) }, true, log), last({ "z" }, false, log),
        ).joinToString(",") + " " + log
    }
    job.startCoroutine(Continuation(EmptyCoroutineContext) { result = it.getOrThrow() })
    return if (result == "4,5,5,5,a2,c5e,2,4,6,4,6,z i:Unknown /who;i:hello;inq") "OK" else result
}
