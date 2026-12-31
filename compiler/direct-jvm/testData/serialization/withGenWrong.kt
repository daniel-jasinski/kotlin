import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date

class GS<T>(val t: KSerializer<T>) : KSerializer<G<T>> {
    override val descriptor = buildClassSerialDescriptor("GS", t.descriptor)
    override fun serialize(encoder: Encoder, value: G<T>) = t.serialize(encoder, value.t)
    override fun deserialize(decoder: Decoder) = G(t.deserialize(decoder))
}
class G<T>(val t: T)

@Serializable class A(@Serializable(GS::class) val s: Date)
