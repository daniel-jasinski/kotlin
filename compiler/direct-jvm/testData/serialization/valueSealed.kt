import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable sealed interface S
@Serializable @JvmInline value class V(val s: A) : S
@Serializable class A(val q: Int) : S

fun box(): String = listOf(
    roundTrip(S.serializer(), V(A(1))),
    roundTrip(S.serializer(), A(2)),
).joinToString()
