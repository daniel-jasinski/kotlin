import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(@Required val s: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(3)),
).joinToString()
