import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@RequiresOptIn annotation class M
@M @Serializable class A(val x: Int)
@Serializable class B(@M val x: Int = 4)
@OptIn(M::class) fun k() = A(1)

fun box(): String = listOf(
    roundTrip(B.serializer(), B()),
).joinToString()
