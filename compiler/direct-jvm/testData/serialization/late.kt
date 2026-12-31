import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { lateinit var x: String }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1).also { it.x = "q" }),
    roundTrip(A.serializer(), A(1)),
).joinToString()
