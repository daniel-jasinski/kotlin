import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A private constructor(val y: Int) { companion object { fun of() = A(4) } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A.of()),
).joinToString()
