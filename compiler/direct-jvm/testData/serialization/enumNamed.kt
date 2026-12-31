import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

enum class E { @SerialName("a") A, B }
@Serializable class C(val e: E, val n: E?, val l: List<E>)

fun box(): String = listOf(
    roundTrip(C.serializer(), C(E.A, null, listOf(E.B))),
).joinToString()
