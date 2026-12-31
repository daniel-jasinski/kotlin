import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val s: String? = null, val x: String = s ?: "n", val y: Int = s?.length ?: 0)

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(A.serializer(), A("t")),
).joinToString()
