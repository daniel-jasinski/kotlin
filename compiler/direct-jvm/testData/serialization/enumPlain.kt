import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

enum class E { A, B }
@Serializable class C(val e: E, val n: E?, val l: List<E>, val m: Map<E, E?>)

fun box(): String = listOf(
    roundTrip(C.serializer(), C(E.A, null, listOf(E.B), mapOf(E.A to null))),
).joinToString()
