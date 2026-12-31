import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable @JvmInline value class V(val s: String)
@Serializable @JvmInline value class W(val v: V?)
@Serializable @JvmInline value class X<T>(val v: T)
@Serializable class A(val v: V, val n: V?, val w: W, val x: X<Int>, val l: List<V>, val d: V = V("q"), val u: X<String?> = X(null))

fun box(): String = listOf(
    roundTrip(A.serializer(), A(V("a"), null, W(null), X(3), listOf(V("z")))),
    roundTrip(V.serializer(), V("1")),
    roundTrip(W.serializer(), W(V("3"))),
    roundTrip(X.serializer(Int.serializer()), X(4)),
).joinToString()
