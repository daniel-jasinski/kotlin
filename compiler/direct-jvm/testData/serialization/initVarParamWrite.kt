import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(var a: Int, val b: Int = ++n + a) { companion object { var n = 0 } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
).joinToString()
