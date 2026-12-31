import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@kotlinx.serialization.Serializable class A(@kotlinx.serialization.SerialName("w") val x: Int, @kotlinx.serialization.Transient val y: Int = 4)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
