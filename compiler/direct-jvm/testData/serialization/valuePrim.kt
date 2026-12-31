import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable @JvmInline value class V(val s: Int)
@Serializable @JvmInline value class L(val s: Long?)
@Serializable class A(val v: V = V(3), val n: V? = null, val l: L = L(null), val m: Map<V, L> = mapOf())

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(A.serializer(), A(V(1), V(2), L(3), mapOf(V(1) to L(null)))),
    roundTrip(V.serializer(), V(1)),
    roundTrip(L.serializer(), L(null)),
).joinToString()
