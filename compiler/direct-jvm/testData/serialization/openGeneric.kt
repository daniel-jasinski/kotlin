import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable open class P<T>(val a: T, val l: List<T>)
@Serializable class Q(val c: Int) : P<String>("q", listOf("r"))
@Serializable class R<X>(val x: X) : P<X?>(x, listOf(null))

fun box(): String = listOf(
    roundTrip(Q.serializer(), Q(1)),
    roundTrip(R.serializer(Int.serializer()), R(1)),
).joinToString()
