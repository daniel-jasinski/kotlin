import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val s: String = "4", val x: Int = try { s.toInt() } catch (e: Exception) { -1 }, val y: Int = if (x > 3) 1 else 2, val z: String = when { s == "4" -> "q"; else -> "r" })

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(A.serializer(), A("t")),
).joinToString()
