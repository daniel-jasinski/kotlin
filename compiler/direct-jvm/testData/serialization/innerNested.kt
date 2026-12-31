import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

class O { inner class I { } @Serializable class A(val a: Int) }

fun box(): String = listOf(
    roundTrip(O.A.serializer(), O.A(1)),
).joinToString()
