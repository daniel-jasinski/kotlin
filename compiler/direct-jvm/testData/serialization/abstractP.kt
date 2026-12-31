import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable abstract class P { abstract val a: Int; val b = 4 }
@Serializable class A(override val a: Int) : P()
@Serializable class C(val p: P, val l: List<P>?)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(1)),
    roundTrip(C.serializer(), C(A(1), null)),
).joinToString()
