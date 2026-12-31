import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable sealed class S<T> { @Serializable class A<T>(val t: T) : S<T>()
 @Serializable class B(val q: Int) : S<Int>()
 @Serializable class C<X, Y>(val x: X, val y: Y?) : S<Y>() }
@Serializable class U(val s: S<Int>, val l: List<S<String>>)

fun box(): String = listOf(
    roundTrip(U.serializer(), U(S.A(1), listOf(S.A("a")))),
    roundTrip(U.serializer(), U(S.B(1), listOf())),
    roundTrip(S.serializer(Int.serializer()), S.A(1)),
).joinToString()
