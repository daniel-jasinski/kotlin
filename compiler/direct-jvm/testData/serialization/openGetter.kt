import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable open class A(open val a: Int = 3)
class B : A() { override val a get() = 7 }

fun box(): String = listOf(
    roundTrip(A.serializer(), B()),
).joinToString()
