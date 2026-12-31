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

@Serializable class A(val s: List<@Serializable(DS::class) Date>, val m: Map<String, @Serializable(DS::class) Date?>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(listOf(Date(1)), mapOf("a" to null, "b" to Date(3)))),
).joinToString()
