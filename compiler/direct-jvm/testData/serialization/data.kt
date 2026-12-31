import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable data class A(val x: Int = 1, val y: A? = null)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(4, A())),
    roundTrip(A.serializer(), A().copy(y = A(3, A(4)))),
).joinToString()
