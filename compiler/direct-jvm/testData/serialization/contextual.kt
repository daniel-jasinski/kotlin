import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import java.util.Date
import support.*

@Serializable class A(@Contextual val x: Date)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(Date(1))),
).joinToString()
