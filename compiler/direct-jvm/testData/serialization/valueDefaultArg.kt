import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable @JvmInline value class V(val s: Int = 4)

fun box(): String = listOf(
    roundTrip(V.serializer(), V()),
).joinToString()
