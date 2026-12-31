import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(@kotlin.jvm.Transient val x: Int = 4, val y: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1, 2)),
).joinToString()
