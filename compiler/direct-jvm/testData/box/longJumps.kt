// WITH_STDLIB
// Inlined copies put more than 32,767 bytes between a jump and its target.
class Sum(var value: Int) {
    fun add(n: Int, text: String) { value = value * 31 + n * 7 + text.length }
}

inline fun ten(f: () -> Unit) { f(); f(); f(); f(); f(); f(); f(); f(); f(); f() }
inline fun many(f: () -> Unit) = ten { ten { ten { f(); f(); f() } } }
const val COPIES = 3000

fun loop(sum: Sum, times: Int): Int {
    var n = 0
    for (i in 0 until times) {
        if (i == 7) break
        if (i % 2 == 1) continue
        many { sum.add(i, "loop"); n++ }
    }
    return n
}

fun branches(sum: Sum, a: Int, b: Long, c: Any?): String {
    val kind = if (a > 3 && b < 10L || c == null) {
        many { sum.add(a, "then"); sum.add(1, "") }
        "then"
    } else "else"
    val other: Any = c ?: a
    return kind + other
}

fun choose(sum: Sum, n: Int): Int = when (n) {
    0 -> 10
    1 -> { many { sum.add(n, "one"); sum.add(n, "one") }; 11 }
    2 -> 12
    1000 -> 13
    else -> 14
}

fun caught(sum: Sum, fail: Boolean): String {
    var state = "start"
    try {
        many { sum.add(1, state); sum.add(2, state) }
        state = "tried"
        if (fail) error("failed")
    } catch (e: IllegalStateException) {
        state += e.message
    } finally {
        state += "finally"
    }
    return state
}

fun until(sum: Sum, limit: Int): Int {
    var rounds = 0
    do {
        many { sum.add(rounds, "round"); sum.add(3, "") }
        rounds++
    } while (rounds < limit && sum.value != 0)
    return rounds
}

/** What the inlined code has to do. */
fun expected(start: Int, times: Int, vararg steps: Pair<Int, Int>): Int {
    var value = start
    repeat(times) { for ((n, length) in steps) value = value * 31 + n * 7 + length }
    return value
}

fun box(): String {
    val sum = Sum(1)
    if (loop(sum, 20) != 4 * COPIES) return "loop"
    var value = 1
    for (i in listOf(0, 2, 4, 6)) value = expected(value, COPIES, i to 4)
    if (sum.value != value) return "loop: ${sum.value}"
    if (loop(sum, 0) != 0 || sum.value != value) return "no loop"

    if (branches(sum, 1, 1L, "x") != "elsex" || branches(sum, 4, 10L, "y") != "elsey" || sum.value != value) return "else"
    if (branches(sum, 4, 1L, "x") != "thenx") return "then"
    value = expected(value, COPIES, 4 to 4, 1 to 0)
    if (branches(sum, 5, 10L, null) != "then5") return "then without a value"
    value = expected(value, COPIES, 5 to 4, 1 to 0)
    if (sum.value != value) return "branches: ${sum.value}"

    if (listOf(0, 1, 2, 1000, 5).map { choose(sum, it) } != listOf(10, 11, 12, 13, 14)) return "choose"
    value = expected(value, 2 * COPIES, 1 to 3)
    if (sum.value != value) return "choose: ${sum.value}"

    if (caught(sum, false) != "triedfinally" || caught(sum, true) != "triedfailedfinally") return "caught"
    value = expected(value, 2 * COPIES, 1 to 5, 2 to 5)
    if (sum.value != value) return "caught: ${sum.value}"

    if (until(sum, 2) != 2) return "until"
    value = expected(expected(value, COPIES, 0 to 5, 3 to 0), COPIES, 1 to 5, 3 to 0)
    if (sum.value != value) return "until: ${sum.value}"
    return "OK"
}
