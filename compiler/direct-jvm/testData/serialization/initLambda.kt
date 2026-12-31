import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int, val b: List<Int> = List(a) { it * a }) { val c = b.map { it + a }; val d = object { val z = a }.z }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
    roundTrip(A.serializer(), A(2, listOf(3))),
).joinToString()
