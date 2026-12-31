import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable sealed interface S { @Serializable class A(val q: Int) : S
 @Serializable enum class E : S { X }
 @Serializable data object O : S }

fun box(): String = listOf(
    roundTrip(S.serializer(), S.A(1)),
    roundTrip(S.serializer(), S.O),
    roundTrip(S.serializer(), S.E.X),
).joinToString()
