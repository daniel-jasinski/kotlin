import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int = Q) { companion object { const val Q = 4; val z = serializer().descriptor.serialName; fun q() = serializer() } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(A.q(), A(2)),
).joinToString()
