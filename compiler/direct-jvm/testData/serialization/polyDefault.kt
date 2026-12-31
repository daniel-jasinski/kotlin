import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: @Polymorphic Any, val l: List<@Polymorphic Any>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1, listOf())),
).joinToString()
