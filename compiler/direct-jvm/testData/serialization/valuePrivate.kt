import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable @JvmInline value class V private constructor(private val s: Int) { companion object { fun of() = V(4) } }

fun box(): String = listOf(
    roundTrip(V.serializer(), V.of()),
).joinToString()
