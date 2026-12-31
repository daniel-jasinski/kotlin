import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable sealed class P(val p: Int) { var z = p + 1 }
@Serializable data class A(val a: Int) : P(a * 2)
@Serializable data class B(val a: String = "x", val b: List<P> = listOf()) : P(3)

fun box(): String = listOf(
    roundTrip(P.serializer(), A(1)),
    roundTrip(P.serializer(), B(b = listOf(A(5)))),
    roundTrip(B.serializer(), B().also { it.z = 8 }),
).joinToString()
