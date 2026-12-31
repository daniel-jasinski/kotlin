import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import support.*

@Serializable(ES::class) enum class E { A, B }
object ES : KSerializer<E> { override val descriptor = PrimitiveSerialDescriptor("ES", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: E) = encoder.encodeInt(value.ordinal); override fun deserialize(decoder: Decoder) = E.entries[decoder.decodeInt()] }
@Serializable class C(val e: E, val f: E?)

fun box(): String = listOf(
    roundTrip(E.serializer(), E.A),
    roundTrip(C.serializer(), C(E.B, E.A)),
).joinToString()
