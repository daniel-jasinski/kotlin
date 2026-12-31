import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Nothing?)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(null)),
).joinToString()
