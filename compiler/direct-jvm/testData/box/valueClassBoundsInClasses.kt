@JvmInline value class S(val s: String)
@JvmInline value class O(val s: String?)
@JvmInline value class N(val i: Int)
@JvmInline value class R<out V, out E>(val inner: Any?) { val ok get() = inner is String }
data class P<T : N, U : S>(val a: T, val b: U, val c: T?, val d: U?)
data class PO<T : O>(val a: T, val b: T?)
abstract class A<T : N> { abstract fun f(x: T): T; abstract var p: T; fun both(x: T) = f(x).i + p.i }
class A1<T : N>(override var p: T) : A<T>() { override fun f(x: T): T = x }
class A2 : A<N>() { override var p: N = N(5); override fun f(x: N): N = N(x.i + 1) }
interface Z<T> { fun z(x: T): T }
class Z1<U : S> : Z<U> { override fun z(x: U): U = x }
inline fun <T : N> twice(x: T, f: (T) -> T): T = f(f(x))
fun <T : N> ref(x: T): Int { val f: (T) -> Int = { it.i }; val g = N::i; return f(x) + g(x) }
fun <T : N> opt(x: T, y: Int = x.i): Int = y
class Del<T : N>(val x: T) { operator fun getValue(a: Any?, b: Any?): T = x }
fun <T : N> del(x: T): Int { val y by Del(x); val z by lazy { x }; return y.i + z.i }
fun <T : N> wh(x: T?): String = when (x) { null -> "none"; else -> "some" + x.i }
fun <T : Any> any(x: T): String { if (x is N) return "n" + x.i; return x.toString() }
fun <T : S> nn(x: T?): T = x ?: throw IllegalStateException()
fun <T : N> cap(x: T): Int { var y = x; val f = { y = x; y.i }; return f() + y.i }
suspend fun <T : N> sus(x: T): T = x
fun <T : UInt> u(x: T): UInt = x + x
fun <T : N> eqn(x: T?, y: T?) = x == y
fun <T : N> T.ext(o: T) = o.i - i

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(P(N(1), S("b"), null, S("d")))
    println(P(N(1), S("b"), N(3), null) == P(N(1), S("b"), N(3), null))
    println(P(N(1), S("b"), null, null).hashCode())
    println(PO(O(null), null))
    println(PO(O("x"), O(null)).copy(b = O("q")))
    println(PO(O(null), O(null)) == PO(O(null), null))
    println(A1(N(2)).both(N(3)))
    println(A2().both(N(3)))
    val a: A<N> = A2()
    a.p = N(9)
    println(a.both(N(1)))
    println(Z1<S>().z(S("z")))
    val z: Z<S> = Z1()
    println(z.z(S("y")))
    println(twice(N(1)) { N(it.i + 1) })
    println(ref(N(2)))
    println(opt(N(7)))
    println(del(N(3)))
    println(wh(N(3)) + wh<N>(null))
    println(any(N(4)) + any("s"))
    println(nn(S("k")))
    println(try { nn<S>(null) } catch (e: IllegalStateException) { "ise" })
    println(cap(N(2)))
    println(u(3u))
    println(eqn(N(1), N(1)))
    println(eqn(N(1), null))
    println(N(1).ext(N(5)))
    val expected = listOf(
        "P(a=1, b=b, c=null, d=d)",
        "true",
        "123969",
        "PO(a=null, b=null)",
        "PO(a=x, b=O(s=q))",
        "false",
        "5",
        "9",
        "11",
        "S(s=z)",
        "S(s=y)",
        "N(i=3)",
        "4",
        "7",
        "6",
        "some3none",
        "n4s",
        "S(s=k)",
        "ise",
        "4",
        "6",
        "true",
        "false",
        "4",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
