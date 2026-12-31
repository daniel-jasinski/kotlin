import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*

@Serializable class A(val a: Int) { companion object : KSerializer<A> { override val descriptor = PrimitiveSerialDescriptor("AA", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: A) = encoder.encodeInt(value.a); override fun deserialize(decoder: Decoder) = A(decoder.decodeInt()) } }
