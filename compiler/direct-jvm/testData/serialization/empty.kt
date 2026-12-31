import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A
@Serializable class B { val x get() = 1 }

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(B.serializer(), B()),
).joinToString()
