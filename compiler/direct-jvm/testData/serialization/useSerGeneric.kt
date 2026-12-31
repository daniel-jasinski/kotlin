@file:UseSerializers(GS::class)

import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import support.*

class GS<T>(val t: KSerializer<T>) : KSerializer<G<T>> {
    override val descriptor = buildClassSerialDescriptor("GS", t.descriptor)
    override fun serialize(encoder: Encoder, value: G<T>) = t.serialize(encoder, value.t)
    override fun deserialize(decoder: Decoder) = G(t.deserialize(decoder))
}
class G<T>(val t: T)

@Serializable class A(val s: G<Int>, val t: List<G<String>?>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(G(1), listOf(null, G("a")))),
).joinToString()
