import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(private val a: Int, internal val b: Int = a) { private val c = a + b; protected val d = c }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
).joinToString()
