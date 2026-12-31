import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.json.*
import support.*

@Serializable @JvmInline value class V(val s: Int) { init { require(s > 0) { "neg" } } }

fun box(): String = listOf(
    roundTrip(V.serializer(), V(1)),
    roundTrip(V.serializer().also { try { Json.decodeFromString(it, "-1") } catch (e: Exception) { println(e) } }, V(3)),
).joinToString()
