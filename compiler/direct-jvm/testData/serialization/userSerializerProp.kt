import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { companion object { val serializer = 4 } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(A.serializer)),
).joinToString()
