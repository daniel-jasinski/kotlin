import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(@JvmField val a: Int, @JvmField var b: String = "q")

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
).joinToString()
