import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val x: Int)
fun q() = serializer<A>() === A.serializer()
@Serializable class B(val x: Boolean, val y: String = serializer<List<A>>().descriptor.toString(), val z: String = serializer<E>().descriptor.toString())
enum class E { Q }

fun box(): String = listOf(
    roundTrip(B.serializer(), B(q())),
).joinToString()
