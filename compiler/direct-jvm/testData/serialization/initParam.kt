import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int, var b: Int = a) { init { b = a + b }; val c = a * b; @Transient var q = run { val z = a; { z + b } } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
    roundTrip(A.serializer(), A(2, 3)),
).joinToString()
