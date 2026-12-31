import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A<T, in U, out V>(val y: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(Int.serializer(), Int.serializer(), String.serializer()), A<Int, Int, String>(1)),
).joinToString()
