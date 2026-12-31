import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Deprecated("no") @Serializable class A(@Deprecated("x") val x: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
