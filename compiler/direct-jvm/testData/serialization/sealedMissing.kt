import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable sealed class S { class A : S() }

fun box(): String = listOf(
    roundTrip(S.serializer(), S.A()),
).joinToString()
