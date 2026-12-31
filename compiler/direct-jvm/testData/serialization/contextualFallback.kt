import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class B(val q: Int)
@Serializable class A(@Contextual val x: B, @Contextual val s: String, @Contextual val l: List<B>, @Contextual val e: String?)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(B(1), "s", listOf(B(3)), null)),
).joinToString()
