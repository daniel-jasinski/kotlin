import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { var b = 3; get() = field + 1; set(v) { field = v * 2 }; val c: Int = 4; get() = field * 2 }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(2)),
    roundTrip(A.serializer(), A(2).also { it.b = 5 }),
).joinToString()
