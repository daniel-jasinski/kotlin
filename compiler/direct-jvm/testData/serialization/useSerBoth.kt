@file:UseSerializers(NDS::class, DS::class)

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
object NDS : KSerializer<Date?> {
    override val descriptor = PrimitiveSerialDescriptor("ND", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Date?) = encoder.encodeLong(value?.time ?: -1)
    override fun deserialize(decoder: Decoder) = Date(decoder.decodeLong())
}

@Serializable class A(val n: Date?, val m: Date, val l: List<Date?>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(null, Date(4), listOf(null, Date(3)))),
).joinToString()
