import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

interface I
@Serializable class X(val q: Int) : I
@Serializable class A<T : I, U : List<T>>(val y: T, val z: U)

fun box(): String = listOf(
    roundTrip(A.serializer(X.serializer(), ListSerializer(X.serializer())), A(X(1), listOf(X(2)))),
).joinToString()
