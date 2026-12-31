import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable open class P(val a: Int = 1) { val b = a + 1 }
@Serializable open class Q(val c: Int) : P(c) { var d: String? = "$c" }
@Serializable class R(val e: List<Int> = listOf(1)) : Q(e.size) { val f = e.size + c }

fun box(): String = listOf(
    roundTrip(R.serializer(), R()),
    roundTrip(Q.serializer(), Q(4)),
    roundTrip(R.serializer(), R(listOf(1,2)).also { it.d = null }),
).joinToString()
