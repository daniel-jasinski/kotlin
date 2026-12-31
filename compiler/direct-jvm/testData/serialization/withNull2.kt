import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date
import support.*

object NDS : KSerializer<Date?> {
    override val descriptor = PrimitiveSerialDescriptor("ND", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Date?) = encoder.encodeLong(value?.time ?: -1)
    override fun deserialize(decoder: Decoder) = Date(decoder.decodeLong())
}

@Serializable class A(@Serializable(NDS::class) val s: Date?)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(Date(4))),
    roundTrip(A.serializer(), A(null)),
).joinToString()
