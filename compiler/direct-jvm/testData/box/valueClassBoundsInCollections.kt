@JvmInline value class N(val i: Int)
@JvmInline value class S(val s: String)
@JvmInline value class W<T : N>(val x: T) { fun f(y: T): Int = x.i + y.i }
@JvmInline value class V<T : S?>(val x: T) { fun g() = x?.s }
fun <T : UInt> j(vararg x: T): Int = x.size + x[0].toInt()
class C<T : N>(vararg val x: T) { val f = x.size }
fun <T : N> dflt(vararg x: T, y: T? = null, z: String = "z"): String = "${x.size}${y?.i}$z"
sealed interface L { fun v(): Int }
@JvmInline value class L1(val a: Int) : L { override fun v() = a }
fun <T : L1> pick(x: T): Int = when (x as L) { is L1 -> x.v() }
fun <T : N> T?.orZero(): Int = this?.i ?: 0
fun <T : N> pair(x: T): Pair<T, T> = x to x
fun <T : N> smart(x: Any, y: T): Boolean = x is N && x == y
fun <K : N, M : MutableMap<K, String>> put(m: M, k: K): M { m[k] = "v"; m[k] += "w"; return m }

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(W(N(1)).f(N(2)))
    println(W(N(1)))
    println(W(N(1)) == W(N(1)))
    println(V<S?>(null).g())
    println(V(S("s")).g())
    println(V<S?>(null))
    println(setOf(W(N(3)), W(N(3))).size)
    println(j(1u, 2u))
    println(C(N(1)).f)
    println(C(N(7)).x[0])
    println(dflt(N(1), y = N(2)))
    println(dflt<N>())
    println(pick(L1(4)))
    println(N(3).orZero())
    println((null as N?).orZero())
    println(pair(N(1)))
    println(smart(N(1), N(1)))
    println(put(HashMap<N, String>(), N(1)))
    val expected = listOf(
        "3",
        "W(x=1)",
        "true",
        "null",
        "s",
        "V(x=null)",
        "1",
        "3",
        "1",
        "N(i=7)",
        "12z",
        "0nullz",
        "4",
        "3",
        "0",
        "(N(i=1), N(i=1))",
        "true",
        "{N(i=1)=vw}",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
