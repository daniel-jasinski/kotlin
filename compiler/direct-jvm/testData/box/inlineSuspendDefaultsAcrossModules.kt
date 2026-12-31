// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
suspend fun half(x: Int): Int = x / 2

suspend inline fun <reified T> first(x: Any, y: Int = 8, other: () -> T): T {
    val q = half(y)
    return if (x is T) x else if (q > 100) throw IllegalStateException() else other()
}

suspend inline fun twice(x: Int = 4, and: Int.() -> Int = { this + 1 }): Int {
    val a = half(x).and()
    return a + half(a)
}

suspend inline fun <T> many(a: String = "a", b: Long = 2L, c: Double = 3.0, crossinline d: suspend (String) -> T): List<T> =
    listOf(d(a), d(b.toString()), d(c.toString()))

class Box(val n: Int) {
    suspend inline fun plus(m: Int = n, use: (Int) -> Unit): Int { val s = half(n) + half(m); use(s); return s }
}

// MODULE: main(lib)
// FILE: main.kt
import kotlin.coroutines.*

var steps = 0

suspend fun pause(x: String): String = suspendCoroutine { steps++; it.resume(x) }

suspend fun test(): String {
    val r = StringBuilder()
    r.append(first<String>("x") { "y" }).append(first<String>(1) { pause("y") }).append(first(1, 3) { pause("z") }).append(' ')
    r.append(twice()).append(' ').append(twice(10)).append(' ').append(twice { this * 3 }).append(' ').append(twice(and = { half(this) }, x = 20)).append(' ')
    r.append(many { pause(it) }).append(many("b", c = 1.5) { it + pause("!") }).append(' ')
    for (i in 1..3) r.append(Box(4).plus { if (it == 4 && i == 2) continue; pause("p"); r.append(it) })
    r.append(' ').append(Box(4).plus(10) { r.append('u') })
    return r.toString()
}

fun box(): String {
    var result = "nothing"
    val run: suspend () -> String = { test() }
    run.startCoroutine(Continuation(EmptyCoroutineContext) { result = it.getOrThrow() })
    if (result != "xyz 4 9 9 7 [a, 2, 3.0][b!, 2!, 1.5!] 4444 u7") return result
    return if (steps == 10) "OK" else "$steps steps"
}
