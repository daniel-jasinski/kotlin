import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: List<Nothing>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(listOf())),
).joinToString()
