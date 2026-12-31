import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import java.util.Date
import support.*

@Serializable @JvmInline value class V(@Contextual val s: Date)

fun box(): String = listOf(
    roundTrip(V.serializer(), V(Date(4))),
).joinToString()
