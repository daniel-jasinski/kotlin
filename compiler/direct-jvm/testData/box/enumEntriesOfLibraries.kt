import kotlin.enums.*

enum class E { A, B { override fun f() = 2 }; open fun f() = 1; companion object : Look<E>(enumEntries<E>()) }
open class Look<T : Enum<T>>(val l: EnumEntries<T>) { fun at(i: Int) = l[i] }
private enum class P { X }

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(enumEntries<E>())
    println(enumEntries<E>() === E.entries)
    println(enumEntries<java.time.DayOfWeek>().size)
    println(enumEntries<LazyThreadSafetyMode>())
    println(E.at(1).f())
    println(enumEntries<P>())
    println(enumEntries<java.time.DayOfWeek>() === java.time.DayOfWeek.entries)
    val expected = listOf(
        "[A, B]",
        "true",
        "7",
        "[SYNCHRONIZED, PUBLICATION, NONE]",
        "2",
        "[X]",
        "false",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
