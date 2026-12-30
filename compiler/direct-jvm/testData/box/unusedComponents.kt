// WITH_STDLIB
val log = StringBuilder()

class P {
    operator fun component1() = 1.also { log.append("one") }
    inline operator fun component2() = 2.also { log.append("two") }
    operator fun component3() = 3.also { log.append("three") }
}

operator fun <T : CharSequence> List<T>.component2(): T = this[1]

fun box(): String {
    val (_, _, c) = P()
    if (c != 3 || log.toString() != "three") return "unused: $c $log"
    log.clear()
    val (_, b: Int, _: Int) = P()
    if (b != 2 || log.toString() != "two") return "typed: $b $log"
    log.clear()
    for ((_, d) in listOf(P())) if (d != 2) return "loop: $d"
    listOf(P()).forEach { (_, _, _) -> }
    if (log.toString() != "two") return "lambda: $log"
    val (s, _) = listOf("O", "x")
    return s + mapOf("K" to 1).map { (k, _) -> k }.single()
}
