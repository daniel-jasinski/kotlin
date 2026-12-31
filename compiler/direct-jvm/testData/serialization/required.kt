import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(@Required val s: Int = 5, val t: Int = 6)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(5)),
    roundTrip(A.serializer(), A()),
).joinToString()
