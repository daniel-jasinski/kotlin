import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: Int, val y: Transient2) 
@Serializable class Transient2(val z: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1, Transient2(2))),
).joinToString()
