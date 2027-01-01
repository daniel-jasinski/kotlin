// MODULE: lib
package p
class Ext(val x: Int)
open class ExtOpen
class Ext3<T>(val x: T)
@JvmInline value class ExtV(val x: Int)
// MODULE: main(lib)
package p

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable

class Empty
class One(val x: Int)
class Var(var x: Int)
class Text(val x: String, val y: List<String>)
class Other(val x: One, val y: Ext)
open class Open(val x: Int)
abstract class Abs
class Below(val z: String) : Open(1)
class BelowExt : ExtOpen()
class Gen<T>(val x: T)
class Gen2<A, B>(val x: A, val y: List<B>)
class Gen3<A, B>(val x: Gen<A>, val y: Ext3<B>, val p: Pair<A, B>)
class Phantom<T>(val x: Int)
data class Data(val x: Int, val y: String?)
object Obj { var x = 1 }
enum class En(var x: Int) { A(1) }
interface Inter
class HasInter(val x: Inter)
sealed class Sealed { class S1(val x: Int) : Sealed(); data object S2 : Sealed() }
@JvmInline value class V(val x: Int)
@JvmInline value class VL(val x: List<Int>)
class HasV(val x: V, val y: VL, val z: ExtV)
@Immutable class Marked(var x: Int)
@Stable interface MarkedI
class BelowMarked(var x: Int) : MarkedI
internal class Inn(val x: Int) { private class Priv(val y: Int); inner class Inner(val z: Int); class Nested(val x: Inn) ; companion object { val q = 1 } }
private class Hidden(val x: Int)
class HasHidden { private val x = Hidden(1) }
class Del(val a: Int) { val x by lazy { 1 }; var y by kotlin.properties.Delegates.notNull<Int>(); val z: Int get() = 1; lateinit var w: String }
class Lam(val x: (Int) -> String, val y: suspend () -> Unit)
class Arr(val x: IntArray)
class Rec(val x: Rec?)
class St(val x: Int) { companion object { @JvmStatic val k = 2; init { println("x") } } }
annotation class Ann
class Jav(val x: java.util.Locale, val y: java.math.BigDecimal)
class Jav2(val x: java.io.File)
fun f() { class Local(val x: Int); val o = object { val z = 1 } ; println(o) }
class Comp(val x: Comparator<Int>, val y: ClosedRange<Int>)
class Lst<T>(val x: T) : ArrayList<T>()
class ByD(val x: Inter) : Inter by x
class Nothing1(val x: Nothing?)
class An(val x: Any)
class UIntC(val x: UInt, val y: Result<Int>)
class RegexC(val x: Regex)
