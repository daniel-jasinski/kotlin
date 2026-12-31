import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Int) { companion object Y { class Companion } }

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
