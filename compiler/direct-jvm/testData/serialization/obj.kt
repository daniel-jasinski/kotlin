import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable object A { val x = 1 }

fun box(): String = listOf(
    roundTrip(A.serializer(), A),
).joinToString()
