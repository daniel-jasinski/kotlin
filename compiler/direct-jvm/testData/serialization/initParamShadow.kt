import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int, val b: Int = a.let { a -> a + 1 }) { val c = run { val a = 3; a + b } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
).joinToString()
