import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import java.util.Date
import support.*

@Serializable(BS::class) class B<T>(val t: Int)
object BS : KSerializer<B<*>> { override val descriptor = PrimitiveSerialDescriptor("BS", PrimitiveKind.INT)
 override fun serialize(encoder: Encoder, value: B<*>) = encoder.encodeInt(value.t)
 override fun deserialize(decoder: Decoder) = B<Any?>(decoder.decodeInt()) }
@Serializable class C(val b: B<Int>, val c: B<Date>?)

fun box(): String = listOf(
    roundTrip(C.serializer(), C(B(1), B(2))),
).joinToString()
