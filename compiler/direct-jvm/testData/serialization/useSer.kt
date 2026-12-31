@file:UseSerializers(DS::class)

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

@Serializable class A(val d: Date, val l: List<Date>, val n: Date?, val s: String)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(Date(1), listOf(Date(2)), null, "")),
).joinToString()
