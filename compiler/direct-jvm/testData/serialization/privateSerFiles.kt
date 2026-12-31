// FILE: a.kt
package p

import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date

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
class GS<T>(val t: KSerializer<T>) : KSerializer<G<T>> {
    override val descriptor = buildClassSerialDescriptor("GS", t.descriptor)
    override fun serialize(encoder: Encoder, value: G<T>) = t.serialize(encoder, value.t)
    override fun deserialize(decoder: Decoder) = G(t.deserialize(decoder))
}
class G<T>(val t: T)


@Serializable(XS::class) class X(val q: Int)
private object XS : KSerializer<X> { override val descriptor = PrimitiveSerialDescriptor("XS", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: X) = encoder.encodeInt(value.q); override fun deserialize(decoder: Decoder) = X(decoder.decodeInt()) }
@Serializable class U(val x: X)

// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import p.*

@Serializable class V(val x: X, val l: List<X?>)

fun box(): String = listOf(
    roundTrip(V.serializer(), V(X(1), listOf(X(2), null))),
    roundTrip(U.serializer(), U(X(1))),
    roundTrip(X.serializer(), X(1)),
).joinToString()
