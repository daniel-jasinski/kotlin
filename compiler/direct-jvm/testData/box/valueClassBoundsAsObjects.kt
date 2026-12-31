@JvmInline value class N(val i: Int)
@JvmInline value class S(val s: String)
@JvmInline value class A(val s: Any?)
fun t(n: String, f: () -> Any?) { println(n + " " + try { f() } catch (e: Throwable) { e.javaClass.name }) }
fun <T : S> l1(vararg x: T): Int { var s = 0; for (y in x) s += y.s.length; return s }
fun <T : A> l2(vararg x: T): String { var s = ""; for (y in x) s += y.s; return s }
fun <T : A> l3(vararg x: T): List<Any?> { val r = ArrayList<Any?>(); for (y in x) r.add(y); return r }
fun <T : N> l4(vararg x: T): Int { var s = 0; for (i in x.indices) s += x[i].i; return s }
fun <T : N> l5(vararg x: T): Int { var s = 0; for ((i, y) in x.withIndex()) s += y.i * i; return s }
fun <T : A> l8(x: Array<T>, y: T): Any? { x[0] = y; return x[0].s }
fun <T : N> l9(x: Array<T>, y: T): Any? { x[0] = y; return x[0].i }
fun <T : N> m1(x: List<T>): Int { var s = 0; for (y in x) s += y.i; return s }
fun <T : A> m2(x: Iterable<T>): Any? { for (y in x) return y; return null }
fun <T : N> m4(x: T): String = buildString { append(x) }
fun <T : N> m5(x: T): String = x.toString() + "a"
fun <T : A> m6(x: T): String = listOf(x).joinToString()
fun <T : A> m8(x: T?): Any? = x
fun <T : A> m9(x: T, y: Any?): Boolean = x == y
fun <T : N> n1(x: T?, y: Any?): Boolean = x == y
fun <T : N> n2(x: T): Boolean = x.equals(x)
fun <T : S> n3(x: T): Comparable<String> = x.s
fun <T : N> n4(x: T): Int = x.hashCode()
fun <T : N> n5(x: T): Any { var y: Any = x; y = listOf(y, x); return y }
fun <T : N> n6(x: T, b: Boolean): Any? = if (b) x else null
fun <T : N> n7(x: T, b: Boolean): T? = if (b) x else null
fun <T : N> n8(x: T): Any = try { x } finally { }
fun <T : N> o1(f: () -> T): Any = f()
fun <T : N> o2(x: T): Any = object { val z = x; override fun toString() = z.toString() }.toString()
fun <T : N> o3(x: T): Any = sequence { yield(x) }.first()
class Bx<T : N>(var v: T) { operator fun plus(o: T): Bx<T> { v = o; return this }; val w get() = v; override fun toString() = v.toString() }
fun <T : N> p1(x: T, y: T?): String = "$x-$y"
fun <T : A> p2(x: T, y: T?): String = "" + x + y + "${x}"
fun <T : S> p3(x: T, y: T?): String = "$x$y" + x + "$x"
fun <T : UInt> p4(x: T): String = "$x"
data class Du<T : UInt>(val v: T)
data class Dt<T : N>(val v: T)
data class Dn<T : N>(val v: T?)
data class Da<T : A>(val v: T, val w: T?)

private val lines = ArrayList<String>()
private fun println(x: Any?) { lines.add(x.toString()) }

fun box(): String {
    t("l1") { l1(S("a"), S("bc")) }
    t("l2") { l2(A("a"), A(null)) }
    t("l3") { l3(A("a"), A(null)) }
    t("l4") { l4(N(1), N(2)) }
    t("l5") { l5(N(1), N(2)) }
    t("l8") { l8(arrayOf(A(1)), A(2)) }
    t("l9") { l9(arrayOf(N(1)), N(2)) }
    t("m1") { m1(listOf(N(1))) }
    t("m2") { m2(listOf(A(1))) }
    t("m4") { m4(N(1)) }
    t("m5") { m5(N(1)) }
    t("m6") { m6(A(1)) }
    t("m8") { m8(A(1)) }
    t("m8n") { m8<A>(null) }
    t("m9") { m9(A(1), A(1)) }
    t("n1") { n1(N(1), N(1)) }
    t("n2") { n2(N(1)) }
    t("n3") { n3(S("1")) }
    t("n4") { n4(N(1)) }
    t("n5") { n5(N(1)) }
    t("n6") { n6(N(1), true) }
    t("n7") { n7(N(1), true) }
    t("n8") { n8(N(1)) }
    t("o1") { o1 { N(1) } }
    t("o2") { o2(N(1)) }
    t("o3") { o3(N(1)) }
    t("bx") { Bx(N(1)) + N(2) }
    t("bw") { (Bx(N(1)) + N(2)).w }
    t("p1") { p1(N(1), N(2)) + p1<N>(N(1), null) }
    t("p2") { p2(A(1), A(2)) + p2<A>(A(null), null) }
    t("p3") { p3(S("a"), S("b")) + p3<S>(S("a"), null) }
    t("p4") { p4(4000000000u) }
    t("du") { Du(4000000000u) }
    t("dt") { Dt(N(1)) }
    t("dn") { Dn(N(1)) }
    t("dnn") { Dn<N>(null) }
    t("da") { Da(A(1), A(2)) }
    t("dan") { Da(A(null), null) }
    t("dc") { Dt(N(1)).component1() }
    t("de") { Dt(N(1)) == Dt(N(1)) }
    val expected = listOf(
        "l1 3",
        "l2 anull",
        "l3 [A(s=a), A(s=null)]",
        "l4 3",
        "l5 2",
        "l8 2",
        "l9 2",
        "m1 1",
        "m2 A(s=1)",
        "m4 N(i=1)",
        "m5 N(i=1)a",
        "m6 A(s=1)",
        "m8 A(s=1)",
        "m8n null",
        "m9 true",
        "n1 true",
        "n2 true",
        "n3 1",
        "n4 1",
        "n5 [N(i=1), N(i=1)]",
        "n6 N(i=1)",
        "n7 N(i=1)",
        "n8 N(i=1)",
        "o1 N(i=1)",
        "o2 N(i=1)",
        "o3 N(i=1)",
        "bx N(i=2)",
        "bw N(i=2)",
        "p1 1-N(i=2)1-null",
        "p2 1A(s=2)1nullnullnull",
        "p3 abaaanullaa",
        "p4 4000000000",
        "du Du(v=-294967296)",
        "dt Dt(v=1)",
        "dn Dn(v=N(i=1))",
        "dnn Dn(v=null)",
        "da Da(v=1, w=A(s=2))",
        "dan Da(v=null, w=null)",
        "dc N(i=1)",
        "de true",
    )
    for ((i, line) in expected.withIndex()) if (lines.getOrNull(i) != line) return "line $i: ${lines.getOrNull(i)} for $line"
    return if (lines.size == expected.size) "OK" else "${lines.size} lines"
}
