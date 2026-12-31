import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import java.util.Date
import support.*

@Serializable class A(@Contextual val x: Date?, val l: List<@Contextual Date>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(null, listOf())),
).joinToString()
