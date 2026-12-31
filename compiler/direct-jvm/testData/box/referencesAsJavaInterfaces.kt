// WITH_STDLIB
// FULL_JDK
import java.util.function.*
import java.util.function.Function

class P(val n: Int, var s: String?) {
    fun f() = n + 1
    fun g(x: Int) = n * x
    override fun toString() = "P$n"
}
fun top(p: P) = "top $p"
fun P.ext(x: String) = "$x$n"
fun defaults(x: Int, y: Int = 10) = x + y
var calls = 0
fun counted(): P { calls++; return P(calls, null) }
@JvmInline value class V(val i: Int) { fun twice() = i * 2 }
fun <T, R> map(f: Function<T, R>, x: T): R = f.apply(x)

class Outer(val base: Int) {
    private fun hidden(x: Int) = base + x
    fun inside() = map(::hidden, 1)
    fun around(k: Int): Int {
        fun local(x: Int) = base + x + k
        return map(::local, 100)
    }
}

class Names {
    fun `f$n`(x: Int) = "member $x"
    fun f(): List<Any?> {
        fun k(x: Int) = "local $x"
        return listOf(map(::k, 1), map(::k, 2), Function<Int, String>(this::`f$n`).apply(3), k(4))
    }
}

fun box(): String {
    val p = P(3, "s")
    if (map(P::n, p) != 3 || map(P::s, p) != "s" || map(P::f, p) != 4 || map(::top, p) != "top P3") return "unbound"
    if (map(p::g, 5) != 15 || map(p::ext, "e") != "e3" || Supplier(p::f).get() != 4) return "bound"
    if (IntSupplier(p::f).asInt != 4 || IntSupplier(p::n).asInt != 3 || ToIntFunction(P::f).applyAsInt(p) != 4) return "primitive result"
    if (IntUnaryOperator(p::g).applyAsInt(2) != 6 || BiFunction(P::g).apply(p, 7) != 21) return "primitive input"
    val s = Supplier(counted()::toString)
    if ("${s.get()} ${s.get()} $calls" != "P1 P1 1") return "receiver evaluated once"
    if (map<Int, P>({ P(it, null) }, 1).n != 1 || BiFunction<Int, String?, P>(::P).apply(8, "x").s != "x") return "constructor"
    val seen = ArrayList<Any?>()
    Consumer<Any?>(seen::add).accept(1)
    Consumer<P>(::top).accept(p)
    if (seen != listOf<Any?>(1)) return "ignored result"
    if (map<Int, Int>(::defaults, 1) != 11) return "default argument"
    if (map(V::twice, V(4)) != 8 || map(V::i, V(5)) != 5 || Supplier(V(6)::twice).get() != 12 || map(::V, 7) != V(7)) return "value class"
    if (Outer(10).inside() != 11 || Outer(10).around(1) != 111) return "captured"
    if (Names().f() != listOf("local 1", "local 2", "member 3", "local 4")) return "names: ${Names().f()}"
    val nothing = Runnable { listOf(1).forEach(IntConsumer(seen::add)::accept) }
    nothing.run()
    if (seen != listOf<Any?>(1, 1)) return "nested: $seen"
    @Suppress("UNCHECKED_CAST")
    try { (Function<P, Int>(P::f) as Function<P?, Int>).apply(null); return "null" } catch (e: NullPointerException) {}
    return "OK"
}
