// K2: smart cast to 'String' is impossible, because 'fin' is a public API property declared in different module.
// MODULE: lib
// FILE: lib.kt
package fl
internal fun helper(x: Int) = x + 1
fun helper(x: Any) = "any"
internal val top = 5
internal var mut = 1
internal class Hid internal constructor(internal val a: Any, val b: Any) { internal fun go() = "go$a"; internal companion object { internal const val K = "kk"; internal fun mk() = Hid(1, "s") } ; internal var v = 3; fun pub() = go() }
open class Base { internal open fun over() = "base"; internal val p = 1; protected val pr = 2; var set = 1; internal set; val fin: Any = "fin"; open val op: Any = "op"; val cus: Any get() = "cus"; val del: Any by lazy { "x" }; internal open val q = 1; private fun priv() {} }
internal object Ob { val z: Any = "z"; internal fun f(x: Hid) = x.b }
internal inline fun <reified T> inl(f: () -> T): String = f().toString() + T::class.java
internal fun interface Fi { fun run(): Int }
internal enum class En { A, B; internal val low get() = name.lowercase() }
internal typealias Al = Hid
@PublishedApi internal fun pubd() = 7
private fun privtop() = 1
data class Priv internal constructor(val a: Int)
sealed class Se { internal class S1 : Se(); class S2 : Se() }
internal suspend fun sus() = 4
internal fun String.ext() = "ext$this"
// MODULE: main(lib)
// FILE: main.kt
import fl.*
fun g(b: Base): Int { if (b.fin is String) return b.fin.length; return 0 }
