import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

sealed interface S { @Serializable class A(val q: Int) : S }
@Serializable class C(val s: S)

fun box(): String = listOf(
    roundTrip(C.serializer(), C(S.A(1))),
).joinToString()
