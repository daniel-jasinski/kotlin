import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: Int = error("zz"))

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
