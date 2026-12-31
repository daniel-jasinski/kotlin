import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Comparable<Int>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
