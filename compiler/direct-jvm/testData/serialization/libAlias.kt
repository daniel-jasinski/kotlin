// MODULE: lib
// FILE: lib.kt
package l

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

typealias D = @Serializable(DS::class) Date
typealias L<T> = List<T>

// MODULE: main(lib)
// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import java.util.Date
import support.*
import l.*

@Serializable class U(val p: L<Int>, val q: D)

fun box(): String = listOf(
    roundTrip(U.serializer(), U(listOf(1), Date(3))),
).joinToString()
