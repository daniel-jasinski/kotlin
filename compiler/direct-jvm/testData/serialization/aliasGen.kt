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

typealias L<T> = List<@Serializable(DS::class) T>
@Serializable class A(val d: L<Date>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(listOf(Date(5)))),
).joinToString()
