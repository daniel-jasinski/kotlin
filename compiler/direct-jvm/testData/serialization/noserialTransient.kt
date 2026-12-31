import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

class X
@Serializable class A(@Transient val x: X? = null)

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
).joinToString()
