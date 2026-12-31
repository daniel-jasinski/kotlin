annotation class bind<@Suppress("unused") T>(val n: Int = 3)
annotation class Co(val bind: bind<*> = bind<Nothing>(), val bs: Array<bind<*>> = [bind<Int>(1), bind<String>(2)])
@Co class A
@Co(bind<Int>(5), [bind<Long>(8)]) class B

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    for (c in listOf(A::class.java, B::class.java)) { val a = c.getAnnotation(Co::class.java); println("${a.bind.n} ${a.bs.map { it.n }}") }
    val expected = listOf(
        "3 [1, 2]",
        "5 [8]",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
