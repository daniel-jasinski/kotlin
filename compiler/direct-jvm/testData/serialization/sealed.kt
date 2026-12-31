import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable sealed class S { abstract val q: Int
 @Serializable @SerialName("a") class A(override val q: Int) : S()
 @Serializable class B(override val q: Int = 3, val s: S? = null) : S()
 @Serializable object C : S() { override val q = 3 }
 @Serializable sealed class D : S() { @Serializable class E(override val q: Int) : D() } }

fun box(): String = listOf(
    roundTrip(S.serializer(), S.A(1)),
    roundTrip(S.serializer(), S.B(s = S.C)),
    roundTrip(S.D.serializer(), S.D.E(4)),
    roundTrip(ListSerializer(S.serializer()), listOf(S.A(1), S.B(), S.C, S.D.E(3))),
    roundTrip(S.B.serializer(), S.B(3)),
).joinToString()
