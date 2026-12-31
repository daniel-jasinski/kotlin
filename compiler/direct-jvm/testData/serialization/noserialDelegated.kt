import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

class X
@Serializable class A(val a: Int) { val x: X by lazy { X() } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
