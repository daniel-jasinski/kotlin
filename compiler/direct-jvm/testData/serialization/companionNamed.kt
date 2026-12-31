import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { companion object X { fun make() = A(4) } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A.make()),
    roundTrip(A.X.serializer(), A.make()),
).joinToString()
