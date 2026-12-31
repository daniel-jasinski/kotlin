import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import support.*

@Serializable(BS::class) class B<T>(val t: T)
class BS<T>(val t: KSerializer<T>) : KSerializer<B<T>> { override val descriptor = buildClassSerialDescriptor("BS", t.descriptor)
 override fun serialize(encoder: Encoder, value: B<T>) = t.serialize(encoder, value.t)
 override fun deserialize(decoder: Decoder) = B(t.deserialize(decoder)) }
@Serializable class C(val b: B<Int>, val c: B<B<String?>>?)

fun box(): String = listOf(
    roundTrip(B.serializer(Int.serializer()), B(1)),
    roundTrip(C.serializer(), C(B(1), B(B(null)))),
).joinToString()
