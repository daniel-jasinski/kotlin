// MODULE: lib
// FILE: lib.kt
package l

import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import kotlinx.serialization.json.*

@Serializable class P(val a: Int, val s: String? = null)
@Serializable class G<T>(val t: T, val l: List<T?> = listOf())
@Serializable enum class E { @SerialName("one") ONE, TWO }
enum class PE { X, Y }
@Serializable object O
@Serializable data object DO
@Serializable sealed class S { @Serializable class A(val q: Int) : S()
 @Serializable class B<T>(val q: T) : S()
 @Serializable object C : S() }
@Serializable sealed class SG<T> { @Serializable class A<T>(val q: T) : SG<T>() }
@Serializable sealed interface I { @Serializable class A(val q: Int) : I }
@Serializable @JvmInline value class V(val s: String)
@Serializable @JvmInline value class VI(val s: Int)
interface Plain
@Serializable class PP(val z: Int) : Plain
@Serializable abstract class Abs { abstract val q: Int }
@Serializable(QS::class) class Q(val x: Int)
object QS : KSerializer<Q> { override val descriptor = PrimitiveSerialDescriptor("QS", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: Q) = encoder.encodeInt(value.x); override fun deserialize(decoder: Decoder) = Q(decoder.decodeInt()) }
@Serializable class Named(val z: Int) { companion object Nm { val k = 3 } }
@Serializable class PrivC(val z: Int) { private companion object { val k = 3 } }
inline fun <reified T> enc(t: T) = Json.encodeToString(t)

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import l.*

@Serializable class U(val p: Plain, val l: List<Plain?>)

fun box(): String = listOf(
    roundTrip(U.serializer(), U(PP(1), listOf(null))),
).joinToString()
