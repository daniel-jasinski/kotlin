import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { private companion object { val z = 4 } }
@Serializable class B(val a: A)

fun box(): String = listOf(
    roundTrip(B.serializer(), B(A(1))),
).joinToString()
