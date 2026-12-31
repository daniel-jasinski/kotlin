import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable abstract class P { abstract var a: Int; open val b: Int get() = 3 }
@Serializable class Q(override var a: Int, override val b: Int = 7) : P()

fun box(): String = listOf(
    roundTrip(Q.serializer(), Q(1)),
).joinToString()
