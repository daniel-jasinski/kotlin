@file:UseSerializers(DS::class, D2::class)

import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date

object DS : KSerializer<Date> {
    override val descriptor = PrimitiveSerialDescriptor("D", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Date) = encoder.encodeLong(value.time)
    override fun deserialize(decoder: Decoder) = Date(decoder.decodeLong())
}

object D2 : KSerializer<Date> by DS
@Serializable class A(val s: Date)
