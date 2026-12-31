import java.util.concurrent.ConcurrentHashMap

class Box<K, V>(val k: K, val v: V) { class In<T>(val t: T) { fun show() = "<$t>"; class Deep<A>(val a: A) { fun d() = a } } fun both() = "$k$v" }
fun interface Check { fun ok(): Boolean }
fun Check(n: Int): Check = Check { n > 1 }
fun interface Only { fun run(x: Int): Int }
class Uses(val make: (Int) -> Check = ::Check)
annotation class Mark<@Suppress("unused") T>
class Tp<@Suppress("unused", "UNUSED") out T, @Suppress("a") K : Any>(val x: T) { fun <@Suppress("b") Q> q(y: Q): Q = y }
inline fun <@Suppress("c") reified R> re(x: Any?) = x is R
fun <T> apply1(x: T, f: (T) -> Any?): Any? = f(x)
fun <T> adder(): (ConcurrentHashMap.KeySetView<T, Boolean>, T) -> Boolean = ConcurrentHashMap.KeySetView<T, Boolean>::add
fun over(f: (Box.In<*>) -> String) = f(Box.In(1))
fun over(f: (Box<*, *>) -> String, x: Int) = f(Box(x, 2))

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(apply1(Box.In("a"), Box.In<String>::show))
    println(apply1(Box.In.Deep(4), Box.In.Deep<Int>::d))
    println(over(Box.In<*>::show))
    println(over(Box<*, *>::both, 7))
    println(Uses().make(2).ok())
    println(Uses().make(1).ok())
    val s = ConcurrentHashMap.newKeySet<String>()
    println(adder<String>()(s, "x"))
    println(s)
    for (@Suppress("UNUSED_VARIABLE") i in 0..1) println(i)
    for (@Suppress("x") (a, b) in listOf(1 to 2)) println(a + b)
    println(Tp<Int, Any>(3).x)
    println(re<String>(""))
    println(listOf(Box.In(1)).map(Box.In<Int>::t))
    val expected = listOf(
        "<a>",
        "4",
        "<1>",
        "72",
        "true",
        "false",
        "true",
        "[x]",
        "0",
        "1",
        "3",
        "3",
        "true",
        "[1]",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
