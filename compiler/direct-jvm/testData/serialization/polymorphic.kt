import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

open class B
@Serializable class A(@Polymorphic val x: B, @Polymorphic val y: Any, @Polymorphic val z: Any?)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(B(), 1, null)),
).joinToString()
