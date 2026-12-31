@file:UseSerializers(SS::class)

import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import support.*

object SS : KSerializer<String> { override val descriptor = PrimitiveSerialDescriptor("SS", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: String) = encoder.encodeInt(value.length); override fun deserialize(decoder: Decoder) = decoder.decodeInt().toString() }
@Serializable class A(val s: String, val l: List<String>, val m: Map<String, Int>?, val n: String? = "abc")

fun box(): String = listOf(
    roundTrip(A.serializer(), A("a", listOf("bb"), null)),
).joinToString()
