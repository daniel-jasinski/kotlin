import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.json.*
import java.util.Date
import support.*

fun q() = try { Json.encodeToString(Date(1)) } catch (e: Exception) { e.toString() }
@Serializable class A(val x: String)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(q())),
).joinToString()
