import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

open class B { var b = 1 }
@Serializable class A(val a: Int) : B()

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
