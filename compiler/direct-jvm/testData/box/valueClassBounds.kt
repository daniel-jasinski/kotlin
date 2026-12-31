@JvmInline value class S(val s: String)
@JvmInline value class O(val s: String?)
@JvmInline value class N(val i: Int)
interface Shape { fun area(): Int }
@JvmInline value class Q(val i: Int) : Shape { override fun area() = i * i }
fun <T : S> a1(x: T?): String = x?.s ?: "null"
fun <T : S?> a2(x: T): String = x?.s ?: "null"
fun <T : S?> a3(x: T?): T? = x
fun <T : O> b1(x: T?): String = x?.s ?: "null"
fun <T : O> b2(x: T): T = x
fun <T : N, U : T> c1(x: U, y: T): Int = x.i + y.i
fun <T : N> c2(x: () -> T): T = x()
fun <T> d1(x: T): Int where T : Shape, T : Any = x.area()
fun <T : Q> d2(x: T): Shape = x
fun <T : Q> T.d3(): Int = area() + i
val <T : N> T.d4: Int get() = i
open class B<T> { open fun f(x: T): T = x }
class D<T : N> : B<T>() { override fun f(x: T): T = x }
interface G<T : S> { fun g(x: T): T; val p: T }
class H(override val p: S) : G<S> { override fun g(x: S): S = S(x.s + p.s) }
class E<T : UInt>(var v: T) { fun plus1(): UInt = v + 1u; fun arr(): Array<Any> = arrayOf(v) }
fun <T : N> e1(x: T): Any = x
fun <T : N> e2(x: T, y: T): Boolean = x == y
fun <T : N> e3(x: T): String = x.toString() + x.hashCode()
fun <T : N> e4(vararg x: T): Int = x.size + x[0].i
fun <T : N> e5(x: T, d: T? = null): Int = x.i + (d?.i ?: 7)
inline fun <reified T : N> e6(x: Any): Boolean = x is T
fun <T : N> e7(x: List<T>): Int { var s = 0; for (n in x) s += n.i; return s }
fun <T : N> e8(x: T): Int { val l = { x.i + 1 }; return l() }

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    println(listOf(a1(S("a")), a1<S>(null), a2(S("b")), a2(null), a3<S?>(S("c")), b1(O(null)), b1<O>(null), b2(O("d")), c1(N(1), N(2)), c2 { N(3) }))
    println(listOf(d1(Q(3)), d2(Q(4)), Q(5).d3(), N(6).d4, D<N>().f(N(7)), (D<N>() as B<N>).f(N(8)), H(S("p")).g(S("q")), (H(S("p")) as G<S>).g(S("r")), (H(S("p")) as G<S>).p))
    println(listOf(E(4u).plus1(), E(5u).arr()[0], e1(N(9)), e2(N(1), N(1)), e2(N(1), N(2)), e3(N(10)), e4(N(11), N(12)), e5(N(1)), e5(N(1), N(2)), e6<N>(N(1)), e6<N>(1), e7(listOf(N(1), N(2))), e8(N(3))))
    val expected = listOf(
        "[a, null, b, null, S(s=c), null, null, O(s=d), 3, N(i=3)]",
        "[9, Q(i=4), 30, 6, N(i=7), N(i=8), S(s=qp), S(s=rp), S(s=p)]",
        "[5, 5, N(i=9), true, false, N(i=10)10, 13, 8, 3, true, false, 3, 4]",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
