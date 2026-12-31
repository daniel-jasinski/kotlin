import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: Int, @Transient val f: suspend () -> Unit = { })

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
