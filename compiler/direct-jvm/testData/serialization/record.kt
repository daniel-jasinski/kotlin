import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@JvmRecord @Serializable data class A(val x: Int, val y: String = "r")

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
