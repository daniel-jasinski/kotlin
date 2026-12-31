import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@OptIn(ExperimentalSerializationApi::class)
@Serializable class A(@EncodeDefault val s: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
