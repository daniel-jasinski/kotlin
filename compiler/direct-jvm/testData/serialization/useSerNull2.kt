@file:UseSerializers(NDS::class)

import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date

object NDS : KSerializer<Date?> {
    override val descriptor = PrimitiveSerialDescriptor("ND", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Date?) = encoder.encodeLong(value?.time ?: -1)
    override fun deserialize(decoder: Decoder) = Date(decoder.decodeLong())
}

@Serializable class A(val n: Date)
