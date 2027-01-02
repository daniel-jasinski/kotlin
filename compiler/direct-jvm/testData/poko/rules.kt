// CASE: onInterface
import dev.drewhamilton.poko.Poko
@Poko interface A
fun box() = ""
// CASE: onObject
import dev.drewhamilton.poko.Poko
@Poko object A
fun box() = ""
// CASE: onEnum
import dev.drewhamilton.poko.Poko
@Poko enum class A(val a: Int) { X(1) }
fun box() = ""
// CASE: onData
import dev.drewhamilton.poko.Poko
@Poko data class A(val a: Int)
fun box() = ""
// CASE: onValue
import dev.drewhamilton.poko.Poko
@Poko @JvmInline value class A(val a: Int)
fun box() = ""
// CASE: onInner
import dev.drewhamilton.poko.Poko
class O { @Poko inner class A(val a: Int) }
fun box() = ""
// CASE: partOnData
import dev.drewhamilton.poko.Poko
@OptIn(dev.drewhamilton.poko.IndependentFunctionsSupport::class) @Poko.ToString data class A(val a: Int)
fun box() = ""
// CASE: noPrimary
import dev.drewhamilton.poko.Poko
@Poko class A { constructor(a: Int) }
fun box() = ""
// CASE: noConstructor
import dev.drewhamilton.poko.Poko
@Poko class A
fun box() = ""
// CASE: noProperties
import dev.drewhamilton.poko.Poko
@Poko class A(a: Int) { val b = a }
fun box() = ""
// CASE: allSkipped
import dev.drewhamilton.poko.Poko
@Poko class A(@Poko.Skip val a: Int)
fun box() = ""
// CASE: writtenAndNoProperties
import dev.drewhamilton.poko.Poko
@Poko class A { override fun equals(other: Any?) = true; override fun hashCode() = 1; override fun toString() = "" }
fun box() = ""
// CASE: contentOfList
import dev.drewhamilton.poko.Poko
@Poko class A(@Poko.ReadArrayContent val a: List<Int>)
fun box() = ""
// CASE: contentOfUnsigned
import dev.drewhamilton.poko.Poko
@OptIn(ExperimentalUnsignedTypes::class)
@Poko class A(@Poko.ReadArrayContent val a: UIntArray)
fun box() = ""
// CASE: contentOfSkipped
import dev.drewhamilton.poko.Poko
@Poko class A(@Poko.ReadArrayContent @Poko.Skip val a: List<Int>, val b: Int)
fun box() = A(listOf(1), 2).toString() + (A(listOf(1), 2) == A(listOf(), 2))
// CASE: contentOfAny
import dev.drewhamilton.poko.Poko
@Poko class A<T>(@Poko.ReadArrayContent val a: Any?, @Poko.ReadArrayContent val b: T)
fun box() = A(intArrayOf(1), arrayOf("a")).toString() + (A(intArrayOf(1), 2) == A(intArrayOf(1), 2))
// CASE: local
import dev.drewhamilton.poko.Poko
fun box(): String { @Poko class A(val a: Int); return A(1).toString().substringBefore('@').substringAfterLast('$') }
// CASE: byAlias
import dev.drewhamilton.poko.Poko
typealias P = Poko
@P class A(val a: Int)
fun box() = A(1).toString().substringBefore('@') + (A(1) == A(1))
// CASE: overridesFinal
import dev.drewhamilton.poko.Poko
@Poko open class A(val a: Int)
class B : A(1) { override fun toString(a: Int) = "" }
fun box() = ""
// CASE: clash
import dev.drewhamilton.poko.Poko
@Poko class A(val a: Int) { @JvmName("toString") fun text() = "" }
fun box() = ""
// CASE: context
import dev.drewhamilton.poko.Poko
@Poko class A(val a: Int) { context(s: String) fun toString() = s }
fun box() = A(1).toString()
// CASE: delegateWithMembers
import dev.drewhamilton.poko.Poko
interface I { override fun toString(): String }
@Poko class J(val n: Int) : I
@Poko class A(val i: I) : I by i
fun box() = A(J(1)).toString()
// CASE: serializableToo
import dev.drewhamilton.poko.Poko
annotation class Serializable
@Poko @Serializable class A(val a: Int)
fun box() = A(1).toString()
// CASE: copyOfPoko
import dev.drewhamilton.poko.Poko
@Poko class A(val a: Int)
fun box() = A(1).copy(2).toString()
// CASE: taken
import dev.drewhamilton.poko.Poko
@Poko class A(val a: Int)
fun box(): String { val (a) = A(1); return "$a" }
// CASE: overJavaList
import dev.drewhamilton.poko.Poko
@Poko class A(val a: Int) : java.util.ArrayList<String>()
fun box() = A(1).toString()
// CASE: overJavaListText
import dev.drewhamilton.poko.*
@OptIn(IndependentFunctionsSupport::class) @Poko.ToString class A(val a: Int) : java.util.ArrayList<String>()
fun box() = A(1).toString()
// CASE: overJavaNumber
import dev.drewhamilton.poko.Poko
@Poko class A(val a: Int) : java.util.Date(1)
fun box() = A(1).toString() + (A(1) == A(1))
// CASE: overKotlinList
import dev.drewhamilton.poko.Poko
@Poko class A(val a: Int, override val size: Int) : AbstractList<Int>() { override fun get(index: Int) = index }
fun box() = A(1, 2).toString() + (A(1, 2) == A(1, 2)) + A(1, 2).hashCode()
// CASE: contentOfParameter
import dev.drewhamilton.poko.Poko
@Poko class A<T>(@Poko.ReadArrayContent val b: T)
fun box() = A(1).toString()
// CASE: overOverloads
import dev.drewhamilton.poko.Poko
open class P { open fun equals(other: P) = true; open fun hashCode(n: Int) = n; private fun toString(s: String) = s; fun equals(a: Any?, b: Any?) = a == b }
@Poko class A(val a: Int) : P()
fun box() = A(1).toString() + (A(1) == A(1))
// CASE: overPrivate
import dev.drewhamilton.poko.Poko
open class P { private fun String.toString() = 1 }
@Poko class A(val a: Int) : P()
fun box() = A(1).toString()
