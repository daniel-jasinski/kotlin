import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

abstract class P { var z = 3; init { z++ } }
@Serializable class Q(val a: Int) : P()

fun box(): String = listOf(
    roundTrip(Q.serializer(), Q(1)),
).joinToString()
