annotation class An
interface Sh { fun area(): Int; fun wide(): Boolean = area() > 9 }
@JvmRecord data class Rec(val a: Int, @An val b: List<String>?, @param:An val c: String = "x", @get:An val d: Long = 5) : Sh { init { require(a > 0) }; constructor(s: String) : this(s.length, null); val e get() = a + 1; override fun area() = a * 2; companion object { const val Z = 1; @JvmStatic fun mk() = Rec("abc"); val held = 3 } }
@JvmRecord data class Ge<T : Comparable<T>>(val t: T, val r: Int) : Comparable<Ge<T>> { override fun compareTo(other: Ge<T>) = t.compareTo(other.t); override fun toString() = "G$t"; class Ne }
class Ou { @JvmRecord data class In(val x: Double, val y: In?) }

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    val r = Rec(3, listOf("q"))
    println(r)
    println(r.a + r.e + r.area())
    println(r == Rec(3, listOf("q")))
    println(r.hashCode() == r.copy().hashCode())
    println(r.copy(a = 9).wide())
    println(Rec.mk())
    println(Rec.held)
    val (a, b) = r
    println("$a$b")
    for (c in Rec::class.java.recordComponents) println("${c.name} ${c.genericType} ${c.accessor.invoke(r)} ${c.annotations.toList()} ${c.accessor.annotations.toList()}")
    println((r as Any) is Record)
    println(Rec::class.java.isRecord)
    println(Ge("a", 2) < Ge("b", 1))
    println(Ge("a", 2).r)
    println(Ou.In(1.0, Ou.In(2.0, null)))
    println(listOf(r).map(Rec::a))
    println(listOf(r).sumOf { it.d })
    println(Ge::class.java.recordComponents.map { "$it ${it.genericType}" })
    try { Rec(0, null) } catch (e: IllegalArgumentException) { println(e.message) }
    val m: Record = r
    println(m.hashCode() == r.hashCode())
    println(Rec::b.get(r))
    println(r::c.get())
    val expected = listOf(
        "Rec(a=3, b=[q], c=x, d=5)",
        "13",
        "true",
        "true",
        "true",
        "Rec(a=3, b=null, c=x, d=5)",
        "3",
        "3[q]",
        "a int 3 [] []",
        "b java.util.List<java.lang.String> [q] [] []",
        "c class java.lang.String x [] []",
        "d long 5 [] [@An()]",
        "true",
        "true",
        "true",
        "2",
        "In(x=1.0, y=In(x=2.0, y=null))",
        "[3]",
        "5",
        "[java.lang.Comparable t T, int r int]",
        "Failed requirement.",
        "true",
        "[q]",
        "x",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
