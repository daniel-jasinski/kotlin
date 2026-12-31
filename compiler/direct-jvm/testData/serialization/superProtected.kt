import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

open class B(val b: Int) { protected constructor() : this(9) }
@Serializable class A(val a: Int) : B(1)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
