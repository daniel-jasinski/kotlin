// FILE: a.kt
package p

import kotlinx.serialization.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*

@Serializable(XS::class) class X(val q: Int)
private class XS : KSerializer<X> { override val descriptor = PrimitiveSerialDescriptor("XS", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: X) = encoder.encodeInt(value.q); override fun deserialize(decoder: Decoder) = X(decoder.decodeInt()) }

// FILE: main.kt
import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*
import p.*

@Serializable class V(val x: X, val l: List<X?>)

fun box(): String = listOf(
    roundTrip(V.serializer(), V(X(1), listOf(X(2), null))),
    roundTrip(X.serializer(), X(1)),
).joinToString()
