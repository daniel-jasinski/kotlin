import kotlin.coroutines.*

open class Outer { inner class In<T>(val t: T); class Ne<T>(val t: T) ; interface I<T> { val v: T }; inner class Im<T>(override val v: T) : I<T> { val w = v }
  fun f(i: I<String>) = (i as Im).w.length; fun g(i: I<Int>): Int = if (i is Im) i.w else 0 }
fun h(i: Outer.I<String>) = (i as Outer.Im).w.length
open class Base { protected companion object { @JvmField protected val E: Any = "e"; protected const val K = 5; @JvmStatic protected fun s() = 6 } }
class De : Base() { companion object { fun <T> x(): T { @Suppress("UNCHECKED_CAST") return E as T }; fun k() = K + s() }; fun y() = E; inner class Q { fun z() = "$E$K" } }
fun boom(): Nothing = throw IllegalStateException("b")
private inline fun <reified T> build(n: Int, f: () -> T): Array<T> = Array(n) { f() }
inline fun ints(n: Int, f: (Int) -> Int) = IntArray(n) { f(it) }
fun ret(n: Int): String { val a = Array(n) { if (it == 2) return "early"; it }; return a.toList().toString() }
fun ret2(n: Int): Int { IntArray(n) { if (it == 2) return 7 else it }; return 8 }
var next: Continuation<Unit>? = null
suspend fun later(x: Int): Int { suspendCoroutine<Unit> { next = it }; return x * 2 }
suspend fun sus() = "" + Array(3) { later(it) }.toList() + IntArray(2) { later(it) + 1 }.toList() + LongArray(2) { i -> later(i).toLong() }.sum()
fun loop(): Int { var r = 0; for (i in 0..5) { val a = Array(2) { if (i < 3) continue; if (i == 5) break; i }; r += a.sum() }; return r }

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    val o = Outer()
    println(o.f(o.Im("abc")))
    println(o.g(o.Im(4)))
    println(h(o.Im("ab")))
    println(De.x<String>())
    println(De.k())
    println(De().y())
    println(De().Q().z())
    var c = 0
    println(build(3) { "x${c++}" }.toList())
    println(ints(3) { it * c }.toList())
    println(ret(2))
    println(ret(4))
    println(ret2(2))
    println(ret2(5))
    println(loop())
    suspend { sus() }.startCoroutine(Continuation(EmptyCoroutineContext) { println(it) })
    while (next != null) { val n = next!!; next = null; n.resume(Unit) }
    val expected = listOf(
        "3",
        "4",
        "2",
        "e",
        "11",
        "e",
        "e5",
        "[x0, x1, x2]",
        "[0, 3, 6]",
        "[0, 1]",
        "early",
        "8",
        "7",
        "14",
        "Success([0, 2, 4][1, 3]2)",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
