package forms.throws6
class E : Exception()
annotation class An(val s: String = "")
@JvmInline value class V @Throws(E::class) constructor(val s: String = "a") {
  @Throws(E::class) constructor(i: Int, j: Int = 1) : this("$i$j")
  @Throws(E::class) fun f(a: Int = 1): Int = a
  @Deprecated("x") fun g(a: Int = 1): Int = a
 }
@JvmInline value class V2 @Deprecated("x") constructor(val s: String = "a")
open class O { @An("q") @Throws(E::class) open suspend fun f(@An a: String, b: List<String>?): String = a
  @Deprecated("x", level = DeprecationLevel.HIDDEN) open suspend fun g(@An a: String): String = a
  @An protected open suspend fun <T : Any> h(@An a: T, z: V): T = a
  @An @JvmSynthetic open suspend fun k(a: Int) = a
 }
interface J { @An("q") @Throws(E::class) suspend fun f(@An a: String, b: List<String>?): String = a
  @An @Throws(E::class) fun String.x(q: Int = 1): Int = q }
class K : J
abstract class L : J { @Throws(E::class) override suspend fun f(a: String, b: List<String>?): String = a }
@JvmInline value class V3 @An("c") constructor(@param:An("p") val s: String) { @An("d") constructor(@An("x") i: Int) : this("$i") }
@JvmInline value class V4(@An("p") val s: String)
@JvmInline value class V5(val s: String) { constructor(i: Int, @An j: Int) : this("$i$j"); @Deprecated("q") constructor(i: Int, k: Long = 1L) : this("$i$k") }
