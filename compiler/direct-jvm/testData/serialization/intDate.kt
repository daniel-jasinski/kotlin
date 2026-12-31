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

@Serializable class A(val x: Int) { var d: String = x.toString(); @Serializable(DS::class) var e: Date? = null }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
    roundTrip(A.serializer(), A(1).also { it.e = Date(4) }),
).joinToString()
