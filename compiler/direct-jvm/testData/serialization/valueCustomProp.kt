import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date
import support.*

object DS : KSerializer<Date> {
    override val descriptor = PrimitiveSerialDescriptor("D", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Date) = encoder.encodeLong(value.time)
    override fun deserialize(decoder: Decoder) = Date(decoder.decodeLong())
}

@Serializable @JvmInline value class V(@Serializable(DS::class) val s: Date)
@Serializable @JvmInline value class U(val s: UInt)

fun box(): String = listOf(
    roundTrip(V.serializer(), V(Date(4))),
    roundTrip(U.serializer(), U(4u)),
).joinToString()
