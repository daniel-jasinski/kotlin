import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

interface I { val q: Int }
@Serializable class II(override val q: Int) : I
@Serializable class A(val a: II) : I by a

fun box(): String = listOf(
    roundTrip(A.serializer(), A(II(4))),
).joinToString()
