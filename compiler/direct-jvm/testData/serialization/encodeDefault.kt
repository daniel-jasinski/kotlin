import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@OptIn(ExperimentalSerializationApi::class)
@Serializable class A(@EncodeDefault val s: Int = 5, @EncodeDefault(EncodeDefault.Mode.NEVER) val t: Int = 6, @EncodeDefault(EncodeDefault.Mode.ALWAYS) val u: Int = 6)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(5)),
    roundTrip(A.serializer(), A(1,2,3)),
).joinToString()
