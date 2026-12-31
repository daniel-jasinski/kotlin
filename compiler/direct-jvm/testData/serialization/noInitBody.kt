import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { val x: Int; init { x = a + 3 } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
