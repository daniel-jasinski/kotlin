import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A<T>(val y: T, val z: T?, val l: List<T>, val m: Map<T, T?>)

fun box(): String = listOf(
    roundTrip(A.serializer(Int.serializer()), A(1, null, listOf(1), mapOf(1 to null))),
    roundTrip(A.serializer(Int.serializer().nullable), A(null, null, listOf(1,null), mapOf(1 to null))),
).joinToString()
