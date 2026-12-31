import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

const val Q = "zz"
@Serializable @SerialName(Q + "k") class A(@SerialName("a$Q") val x: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
