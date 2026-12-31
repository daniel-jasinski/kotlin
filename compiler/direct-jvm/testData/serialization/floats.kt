import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Double = 0.0, val b: Float = -0.0f, val c: Double? = Double.NaN, val d: Float? = 1f, val e: Double = Double.NaN)

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(A.serializer(), A(-0.0, 0.0f, 0.0, null, 1.0)),
    roundTrip(A.serializer(), A(c = -0.0)),
).joinToString()
