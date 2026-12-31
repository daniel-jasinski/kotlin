fun interface Kr { fun run(x: Int): String }
fun interface Ge<T> { fun g(x: T): T }
fun one(): Any = ::Kr
fun two(f: (Int) -> String) = f.let(::Kr)
fun three(): ((String) -> String) -> Ge<String> = ::Ge
fun interface Su { suspend fun s(x: Int): Int }
fun interface Rc { fun String.r(): Int }
fun interface Bs : Kr
class Ho { fun interface Ni { fun n(): Int }; private fun interface Pr { fun p() : Int }; fun q() = listOf<() -> Int>({ 5 }).map(::Pr).map { it.p() } }
fun four(): KRef = ::Kr
typealias KRef = kotlin.reflect.KFunction1<(Int) -> String, Kr>

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(one() == ::Kr)
    println(one() == ::Bs)
    println(one().hashCode() == (::Kr).hashCode())
    println(one())
    println(two { "<$it>" }.run(3))
    println(three()({ it + "!" }).g("a"))
    println(four()({ "$it" }).run(4))
    println(four().name)
    println(listOf<() -> Int>({ 1 }, { 2 }).map(Ho::Ni).map { it.n() })
    println(Ho().q())
    val r = ::Rc
    println(with(r({ length })) { "abc".r() })
    println(listOf<(Int) -> String>({ "a$it" }).map(::Bs).first().run(1))
    try { @Suppress("UNCHECKED_CAST") (::Kr as (Any?) -> Any)(null) } catch (e: NullPointerException) { println("refused") }
    val s: (suspend (Int) -> Int) -> Su = ::Su
    println(s({ it }) is Su)
    val l: (Int) -> String = { "l$it" }
    println((::Kr)(l) == (::Kr)(l))
    println(Kr(l) == (::Kr)(l))
    val expected = listOf(
        "true",
        "false",
        "true",
        "fun interface Kr",
        "<3>",
        "a!",
        "4",
        "null",
        "[1, 2]",
        "[5]",
        "3",
        "a1",
        "refused",
        "true",
        "true",
        "true",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
