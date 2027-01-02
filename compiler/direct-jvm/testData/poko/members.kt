// CASE: plain
import dev.drewhamilton.poko.Poko

@Poko class Point(val x: Int, var y: Long, val name: String?, other: Int) { val sum = x + other }

fun box(): String {
    val p = Point(1, 2, "a", 3)
    val q = Point(1, 2, "a", 4)
    val r = Point(1, 2, null, 3)
    return listOf(p, p == q, p == r, p.equals(null), p.equals("a"), p.hashCode() == q.hashCode(), p.hashCode(), r.hashCode(), r, q.also { it.y = 9 }, p == q).joinToString()
}
// CASE: one
import dev.drewhamilton.poko.Poko

@Poko class I(val v: Int)
@Poko class B(val v: Boolean)
@Poko class S(val v: String?)
@Poko class U(val v: UInt)
@Poko class N(val v: Int?)

fun box() = listOf(I(5), B(true), S(null), S("s"), U(4000000000u), N(null), N(3)).joinToString { "$it ${it.hashCode()}" }
// CASE: types
import dev.drewhamilton.poko.Poko

enum class E { A, B }
@JvmInline value class V(val s: String)
@JvmInline value class W(val s: String?)
@JvmInline value class X(val n: Int)
@Poko class All(
    val a: Byte, val b: Short, val c: Char, val d: Float, val e: Double, val f: Boolean, val g: UByte, val h: ULong?, val i: E, val j: V, val k: V?, val l: W, val m: W?, val n: X, val o: X?,
    val p: List<Int>, val q: Any?, val r: () -> Unit, val s: Float?, val t: Double?, val u: Result<Int>, val v: kotlin.time.Duration, val w: Nothing?, val x: Unit,
)
val nothing = {}
fun make(d: Float, e: Double, s: Float?, l: W?) =
    All(1, 2, 'c', d, e, true, 200u, 5u, E.B, V("v"), null, W(null), l, X(4), null, listOf(1), "q", nothing, s, 0.0, Result.success(3), kotlin.time.Duration.ZERO, null, Unit)

fun box(): String {
    val all = listOf(make(1f, 1.0, 1f, null), make(1f, 1.0, 1f, W(null)), make(Float.NaN, Double.NaN, Float.NaN, null), make(Float.NaN, Double.NaN, Float.NaN, null), make(0f, 0.0, 0f, null), make(-0f, 0.0, 0f, null), make(0f, -0.0, 0f, null), make(0f, 0.0, -0f, null))
    return all.joinToString { a -> a.toString().replace(Regex("r=[^,]*"), "") + all.map { it == a } + all.map { it.hashCode() == a.hashCode() } }
}
// CASE: generic
import dev.drewhamilton.poko.Poko

@Poko class Box<T, N : Number>(val t: T, val n: N, val list: List<T>)
@Poko class Arr<T>(val t: T, val a: Array<T>)
@Poko class Value<T : V>(val t: T)
@JvmInline value class V(val s: String)

fun box(): String {
    val a = arrayOf(1)
    return listOf(Box("a", 1, listOf("b")), Box(null, 1.0, listOf()), Value(V("x")), Value(V("x")) == Value(V("x")), Arr(2, a) == Arr(2, a), Arr(2, a) == Arr(2, arrayOf(1)), Arr(2, a), Box("a", 1, listOf("b")).hashCode()).joinToString()
}
// CASE: arrays
import dev.drewhamilton.poko.Poko

@Poko class A(val a: Array<String>, val b: IntArray, val c: BooleanArray?, val d: Array<IntArray>?, val e: UIntArray)
@OptIn(ExperimentalUnsignedTypes::class)
fun box(): String {
    val a = arrayOf("a"); val b = intArrayOf(1); val c = booleanArrayOf(true)
    val x = A(a, b, c, null, uintArrayOf(1u)); val y = A(a, b, c, null, uintArrayOf(1u)); val z = A(arrayOf("a"), b, null, null, x.e)
    return listOf(x, x == y, x == z, x.hashCode() == y.hashCode(), x == A(a, b, c, null, x.e), z).joinToString()
}
// CASE: content
import dev.drewhamilton.poko.Poko

@Poko class A(
    @Poko.ReadArrayContent val a: Array<String>, @Poko.ReadArrayContent val b: IntArray, @Poko.ReadArrayContent val c: CharArray?,
    @property:Poko.ReadArrayContent val d: Array<IntArray>?, @Poko.ReadArrayContent val e: DoubleArray, @Poko.ReadArrayContent val f: Array<out Array<String?>?>,
)
@Poko class One(@Poko.ReadArrayContent val a: LongArray)
@Poko class Two(@Poko.ReadArrayContent val a: Array<Any?>?)
fun make(s: String, d: Double = 0.0) = A(arrayOf(s), intArrayOf(1, 2), charArrayOf('x'), arrayOf(intArrayOf(3)), doubleArrayOf(d), arrayOf(arrayOf("a", null), null))
fun box(): String {
    val n = A(arrayOf(), intArrayOf(), null, null, doubleArrayOf(Double.NaN), arrayOf())
    return listOf(make("a"), make("a") == make("a"), make("a") == make("b"), make("a", -0.0) == make("a"), make("a").hashCode(), n, n.hashCode(), n == make("a"), make("a") == n,
        One(longArrayOf(1, 2)), One(longArrayOf(1)) == One(longArrayOf(1)), One(longArrayOf(1)).hashCode(), Two(null), Two(null).hashCode(), Two(null) == Two(arrayOf()), Two(arrayOf(null, intArrayOf(1)))).joinToString()
}
// CASE: skip
import dev.drewhamilton.poko.Poko

@Poko class A(val a: Int, @Poko.Skip val b: Int, val c: String, @property:Poko.Skip var d: () -> Unit)
@Poko class B(@Poko.Skip val a: Int, val b: Int)
fun box() = listOf(A(1, 2, "c") {}, A(1, 2, "c") {} == A(1, 3, "c") {}, A(1, 2, "c") {} == A(1, 2, "d") {}, A(1, 2, "c") {}.hashCode(), B(1, 2), B(1, 2).hashCode(), B(2, 2) == B(1, 2)).joinToString()
// CASE: parts
import dev.drewhamilton.poko.IndependentFunctionsSupport
import dev.drewhamilton.poko.Poko

@OptIn(IndependentFunctionsSupport::class) @Poko.EqualsAndHashCode class A(val a: Int)
@OptIn(IndependentFunctionsSupport::class) @Poko.ToString class B(val a: Int)
@OptIn(IndependentFunctionsSupport::class) @Poko.ToString @Poko.EqualsAndHashCode class C(val a: Int)
@OptIn(IndependentFunctionsSupport::class) @Poko @Poko.ToString class D(val a: Int)
fun box() = listOf(A(1) == A(1), A(1).hashCode(), A(1).toString().startsWith("A@"), B(1), B(1) == B(1), C(1), C(1) == C(1), D(1), D(1) == D(1)).joinToString()
// CASE: written
import dev.drewhamilton.poko.Poko

@Poko class A(val a: Int) { override fun toString() = "own" }
@Poko class B(val a: Int) { override fun hashCode() = 7 }
@Poko class C(val a: Int) { override fun equals(other: Any?) = other is C; fun hashCode(seed: Int) = seed; fun String.toString() = "x" }
@Poko class D(val a: Int) { fun equals(other: D) = true; fun toString(n: Int) = "$n" }
fun box() = listOf(A(1), A(1) == A(1), B(1), B(1).hashCode(), B(1) == B(1), C(1), C(1) == C(2), C(1).hashCode(), C(1).hashCode(8), D(1).equals(D(2)), D(1) == D(2), D(1).toString(3), D(1)).joinToString()
// CASE: above
import dev.drewhamilton.poko.Poko

abstract class P { final override fun toString() = "P"; abstract override fun hashCode(): Int }
abstract class Q : P() { override fun equals(other: Any?) = false }
open class R { override fun hashCode() = 3; final override fun equals(other: Any?) = other is R }
interface I { override fun toString(): String; val n: Int }
@Poko class A(val a: Int) : P()
@Poko class B(val a: Int) : Q()
@Poko class C(val a: Int) : R()
@Poko class D(override val n: Int) : I
fun box() = listOf(A(1), A(1).hashCode(), A(1) == A(1), B(1), B(2).hashCode(), B(1) == B(1), C(1).hashCode(), C(1) == C(2), C(1).toString(), D(4), D(4) == D(4)).joinToString()
// CASE: javaAbove
import dev.drewhamilton.poko.Poko

@Poko class B(val a: Int) : Exception("b")
@Poko class C(val a: Int) : java.util.TimerTask() { override fun run() {} }
fun box() = listOf(B(1), B(1) == B(1), B(2).hashCode(), C(2), C(2) == C(2)).joinToString()
// CASE: hierarchy
import dev.drewhamilton.poko.Poko

@Poko open class A(open val a: Int)
@Poko class B(override val a: Int, val b: Int) : A(a + 1)
class C(a: Int) : A(a) { override val a = 9; override fun toString() = "C" + super.toString() }
@Poko abstract class D(val a: Int) { abstract fun f() }
@Poko sealed class E(val a: Int) { class F : E(1); object G : E(1) }
fun box() = listOf(A(1), B(1, 2), C(1), A(1) == B(0, 2), A(1) == C(1), C(1) == A(1), B(0, 2) == A(1), B(1, 2).hashCode(), object : D(3) { override fun f() {} }, E.F(), E.F() == E.G, E.F() == E.F()).joinToString()
// CASE: nested
import dev.drewhamilton.poko.Poko

class Outer { @Poko class In(val a: Int) { @Poko class Deep(val b: Int) }; companion object { @Poko class Of(val a: Int) }
    @Poko private class Hidden(private val a: Int); fun hidden() = Hidden(2).toString() }
fun box() = listOf(Outer.In(1), Outer.In.Deep(1), Outer.Companion.Of(1), Outer().hidden()).joinToString()
// CASE: constructors
import dev.drewhamilton.poko.Poko

@Poko class A private constructor(val a: Int, val b: String) { constructor(a: Int) : this(a, "x"); init { require(a > 0) } }
@Poko class B(vararg val a: Int)
@Poko class C(val a: Int = 3, @JvmField val b: String = "b")
fun box() = listOf(A(1), A(1) == A(1), B(1, 2), C(), C() == C(3)).joinToString()
// CASE: getters
import dev.drewhamilton.poko.Poko

interface HasName { val name: String }
@Poko class A(override val name: String, private val secret: Int, internal val inside: Int, @get:JvmName("other") val named: Int) : HasName
fun box() = listOf(A("n", 1, 2, 3), A("n", 1, 2, 3) == A("n", 2, 2, 3)).joinToString()
// CASE: delegation
import dev.drewhamilton.poko.Poko

interface I { fun f() = "f" }
class J : I
@Poko class A(val i: I, val n: Int) : I by i
fun box(): String { val j = J(); return listOf(A(j, 1) == A(j, 1), A(j, 1).f(), A(j, 1).toString().startsWith("A(i=J@")).joinToString() }
// CASE: reflection
import dev.drewhamilton.poko.Poko

@Poko class A(val a: Int, @Poko.Skip @get:Deprecated("") val b: Int)
@Poko open class B(val a: Int)
fun box() = (A::class.java.declaredMethods + B::class.java.declaredMethods).map { m -> "$m ${m.parameters.map { it.toString() }} ${m.annotations.toList()} ${m.parameterAnnotations.map { it.toList() }}" }.sorted().joinToString()
// CASE: imported
@file:OptIn(dev.drewhamilton.poko.IndependentFunctionsSupport::class)
import dev.drewhamilton.poko.Poko.EqualsAndHashCode
import dev.drewhamilton.poko.Poko.Skip
import dev.drewhamilton.poko.Poko as Text

@EqualsAndHashCode class A(val a: Int, @Skip val b: Int)
@Text class B(val a: Int)
fun box() = listOf(A(1, 2) == A(1, 3), B(2)).joinToString()
// CASE: otherPoko
annotation class Poko
@Poko class A(val a: Int)
@Poko interface B
fun box() = (A(1) == A(1)).toString()
// CASE: twoModules
// MODULE: lib
import dev.drewhamilton.poko.Poko

@Poko open class A(open val a: Int, val b: String)
@Poko class Last(val a: Int)
// MODULE: main(lib)
import dev.drewhamilton.poko.Poko

@Poko class B(override val a: Int, val c: Int) : A(a, "b")
class C : A(1, "c") { override fun toString() = super.toString() + super.hashCode(); override operator fun equals(other: Any?) = super.equals(other); override fun hashCode() = super.hashCode() }
fun box() = listOf(A(1, "b"), A(1, "b") == A(1, "b"), B(1, 2), C(), C() == C(), Last(1), Last(1) == Last(1), Last::equals.name, Last(2).hashCode()).joinToString()
// CASE: references
import dev.drewhamilton.poko.Poko

@Poko class A(val a: Int)
fun box(): String { val f = A(1)::equals; val g = A::hashCode; val h: (A) -> String = A::toString; return listOf(f(A(1)), g(A(5)), h(A(6)), setOf(A(1), A(1)).size, mapOf(A(1) to 2)[A(1)]).joinToString() }
// CASE: smartCast
import dev.drewhamilton.poko.Poko

@Poko class A(val a: String?) { fun f(): Int = if (this == A("x") && a != null) a.length else 0 }
object O { override fun equals(other: Any?) = true; override fun hashCode() = 0 }
fun box(): String { val a = A("x"); return listOf(a.f(), a == A("x"), when (a) { A("y") -> 1; A("x") -> 2; else -> 3 }, a in listOf(A("x"))).joinToString() }
// CASE: results
import dev.drewhamilton.poko.Poko

@Poko open class A(val n: Int)
class B : A(1) { override fun toString() = "b"; override fun hashCode() = 2; override fun equals(other: Any?) = true }
fun box() = listOf(A(1), B()).joinToString()
