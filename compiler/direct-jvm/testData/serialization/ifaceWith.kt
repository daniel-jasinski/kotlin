import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import support.*

@Serializable(AS::class) interface A { val v: Int }
class AI(override val v: Int) : A
object AS : KSerializer<A> { override val descriptor = PrimitiveSerialDescriptor("AS", PrimitiveKind.INT); override fun serialize(encoder: Encoder, value: A) = encoder.encodeInt(value.v); override fun deserialize(decoder: Decoder): A = AI(decoder.decodeInt()) }
@Serializable class C(val a: A, val b: A?)

fun box(): String = listOf(
    roundTrip(A.serializer(), AI(1)),
    roundTrip(C.serializer(), C(AI(1), null)),
).joinToString()
