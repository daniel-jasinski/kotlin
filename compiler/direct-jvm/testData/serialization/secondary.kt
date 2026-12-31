import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val y: Int) { constructor(x: String) : this(x.length) }

fun box(): String = listOf(
    roundTrip(A.serializer(), A("ab")),
).joinToString()
