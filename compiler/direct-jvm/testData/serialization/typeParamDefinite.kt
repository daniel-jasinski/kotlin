import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A<T>(val y: T & Any)

fun box(): String = listOf(
    roundTrip(A.serializer(Int.serializer()), A(1)),
).joinToString()
