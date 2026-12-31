import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import support.*

@Serializable(A.Companion::class) class A(val a: Int) { companion object : KSerializer<A> { override val descriptor = PrimitiveSerialDescriptor("AA", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: A) = encoder.encodeInt(value.a); override fun deserialize(decoder: Decoder) = A(decoder.decodeInt()) } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
    roundTrip(A, A(2)),
).joinToString()
