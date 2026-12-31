import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable @SerialName("vv") @JvmInline value class V(@SerialName("q") val s: Int)

fun box(): String = listOf(
    roundTrip(V.serializer(), V(3)),
).joinToString()
