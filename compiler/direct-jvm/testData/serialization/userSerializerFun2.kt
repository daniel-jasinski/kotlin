import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { companion object { fun serializer(x: Int) = x } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(A.serializer(4))),
).joinToString()
