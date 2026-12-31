import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

interface I { val q: Int }
class II(override val q: Int) : I
@Serializable class A(val a: Int) : I by II(a)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
).joinToString()
