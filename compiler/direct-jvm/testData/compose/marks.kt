// FILE: other.kt
package q
import androidx.compose.runtime.*

class Plain(val x: Int)
class Loud(val x: Int) { companion object { init { log.add("Loud") } } }
class Louder(var x: Int) { companion object { init { log.add("Louder") } } }
class Pairing<A, B>(val a: A, val b: B)
open class Base(val x: List<Int>)
enum class E { A { val y = 1 }, B }
@Stable interface Held
interface Free
@JvmInline value class Meters(val x: Loud)
@JvmInline value class Names(val x: List<String>)
@StableMarker @Retention(AnnotationRetention.BINARY) annotation class Sure
val log = ArrayList<String>()

// FILE: main.kt
import androidx.compose.runtime.*
import q.*

class Two(val a: List<Int>, val b: List<Int>)
class Three(val a: List<Int>, val b: List<Int>, val c: Plain)
class OneList(val a: List<Int>)
class ListAndStable(val a: List<Int>, val c: Plain)
open class OpenOne(val a: Int)
open class OpenTwo(val a: List<Int>)
open class OpenThree(val a: Plain)
class Order(val a: Loud, val b: Louder)
class Order2(val b: Louder, val a: Loud, val c: Louder)
class Nested<T>(val a: Box<Box<T>>, val b: Box<T>)
class Nested2(val a: Box<Box<Int>>, val b: Box<Int>)
class Nested3<T>(val b: Box<T>, val a: Box<Box<T>>)
class Box<T>(val v: T)
class Far<T>(val a: Pairing<T, Int>, val b: Pairing<String, List<T>>)
class Far2(val a: Pairing<Int, Plain>, val b: Pairing<String, E>)
class Far3<in A, out B : Any>(private val a: Pairing<in A, out B>)
class Far4(val a: Pairing<*, Int>)
class Two2<A, B>(val b: B) { inner class In(val x: A) ; val i: In? = null }
class Uses(val x: Two2<Int, String>.In)
class Std(val a: Pair<Int, String>, val t: Triple<Int, Plain, E>, val c: Comparator<Int>, val r: ClosedRange<Int>)
class Std2<T>(val a: Pair<T, List<T>>)
class Std3(val a: Result<Int>)
class Std4(val a: java.math.BigInteger, val b: java.util.Locale, val c: java.math.BigDecimal)
class Jav(val a: java.io.File)
class Runs(val a: Runnable)
class Rec1(val next: Rec1?)
class Rec2(val next: Rec3?)
class Rec3(val next: Rec2?)
class Sub(x: List<Int>) : Base(x)
class Sub2 : OpenOne(1)
class Sub3 : OpenTwo(listOf())
class Sub4(val p: Int) : OpenThree(Plain(1))
class SubG<T>(val p: T) : GenBase<T>()
abstract class GenBase<T> { var z: T? = null }
open class GenOpen<T>(val t: T)
class SubH<T>(val p: T) : GenOpen<T>(p)
class SubI : GenOpen<Int>(1)
class H(val a: Held, val b: E)
class H2 : Held { var x = 1 }
class H3(val h: H2)
class H4(val h: Free)
class M(val m: Meters); class M2(val m: Names); class M3(val m: Meters, val n: Names)
@Sure class SureOne(var x: Int)
@Mine class MineOne(var x: Int)
@StableMarker annotation class Mine
class Late { lateinit var x: String }
class Lz { val x by lazy { 1 } }
class DelO { val x by Dele }
object Dele { operator fun getValue(a: Any?, b: Any?) = 1 }
class DelC { val x by DeleC() ; var y by DeleC() }
class DeleC { operator fun getValue(a: Any?, b: Any?) = 1; operator fun setValue(a: Any?, b: Any?, c: Int) {} }
class DelV { private var z = 1; var y by this::z }
class By1(val p: HeldImpl) : Free2 by p
class By2(p: HeldImpl) : Free2 by p
class By3 : Free2 by HeldImpl()
class By4(p: Free2) : Free2 by p
class By5 : Free2 by Louds()
interface Free2
class HeldImpl : Free2
class Louds(val x: Loud? = null) : Free2
class Getter { val x get() = ArrayList<Int>() }
class Secret { private val x = object { val y = 1 }; private val z = object : Free2 { var q = 1 } }
class Secret2 { private val x = object { val y = 1 } }
class Secret3<T> { private val x = object { val y: T? = null } }
class Hid private constructor(private val h: Hidden); private class Hidden(val x: Plain)
class Hid2 private constructor(private val h: Hidden2); private class Hidden2(var x: Plain)
class Fn(val a: () -> Unit, val b: (Int) -> String, val c: Function<Int>, val d: kotlin.reflect.KFunction1<Int, Int>)
class Fn2(val a: suspend () -> Unit)
class Fn3(val p: kotlin.reflect.KProperty0<Int>)
class Uns(val a: UInt, val b: ULong)
class Strs(val a: CharSequence, val b: String?)
class Arrs(val a: IntArray); class Arrs2(val a: Array<String>)
class Bnd<T : Plain>(val a: T); class Bnd2<T>(a: T)
class Java1 { val x = System.getProperty("os.name") }
class Java2 { val x = java.util.Collections.singletonList(1); val y = java.util.Collections.singletonList(1) }
class Comp { companion object { var x = 1; val log2 = log.add("Comp") } }
class Comp2(val x: Loud) { companion object { val log2 = log.add("Comp2") } }
object Ob { var x = 1 }
data object Ob2
class In1 { class N(var a: Int); object O { class D }; interface I { class Z } ; enum class E2 { Q; class W } ; internal class T(val u: N); protected class P(val u: N) ; private class R }
internal class Int1(val a: Plain)
@PublishedApi internal class Int2(val a: Plain)
data class Dat(val a: Plain, val b: String)
sealed class Sl { class A(val x: Int) : Sl(); object B : Sl(); data class C(val x: Sl) : Sl() }
class SlU(val a: Sl.A, val b: Sl.B); class SlV(val a: Sl)
class Exc(val m: String) : Exception(m)
class Num(val m: Number, val n: Any)
class Thread2 : Thread()
fun local() { class L(val x: Int); L(1) }
fun box(): String { local(); Order(Loud(1), Louder(1)); Order2(Louder(1), Loud(1), Louder(1)); Comp2(Loud(1)); return log.toString() }

// FILE: delegates.kt
package delegates
interface C
class B : C
class B2 : C
val x = B(); val n: B? = null
fun <T> id(t: T) = t
fun <T> mk(): T = B() as T
class D1 : C by when (1) { 1 -> x; else -> x }
class D2 : C by if (x == x) x else B()
class D3 : C by (n ?: x)
class D4 : C by try { x } finally { }
class D5 : C by id(x)
class D6 : C by (run { x })
class D7 : C by (x.let { it })
class D8 : C by (x)
class D9 : C by n!!
class D10 : C by mk()
class D11 : C by if (x == x) x else B2()
class D12 : C by listOf(x)[0]
class D13(val p: B) : C by (p)
class D14(p: B) : C by p
class D15 : C by (x.apply { })
class D16 : C by (x as B)
