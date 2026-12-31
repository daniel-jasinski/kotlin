import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import support.*

@Serializable(VS::class) @JvmInline value class V(val s: Int)
object VS : KSerializer<V> { override val descriptor = PrimitiveSerialDescriptor("VS", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: V) = encoder.encodeInt(value.s); override fun deserialize(decoder: Decoder) = V(decoder.decodeInt()) }
@Serializable class A(val v: V, val w: V?)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(V(1), null)),
).joinToString()
