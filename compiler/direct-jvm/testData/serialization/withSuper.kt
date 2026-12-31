import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date

object DS : KSerializer<Date> {
    override val descriptor = PrimitiveSerialDescriptor("D", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Date) = encoder.encodeLong(value.time)
    override fun deserialize(decoder: Decoder) = Date(decoder.decodeLong())
}

open class X; class Y : X()
object Q : KSerializer<X> { override val descriptor = DS.descriptor; override fun serialize(encoder: Encoder, value: X) = encoder.encodeLong(1); override fun deserialize(decoder: Decoder) = X() }
@Serializable class A(@Serializable(Q::class) val s: Y)
