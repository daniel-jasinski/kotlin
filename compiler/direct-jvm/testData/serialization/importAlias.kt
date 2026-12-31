import kotlinx.serialization.Serializable as Ser

import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Ser class A(val x: Int)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
