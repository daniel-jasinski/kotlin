import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import kotlinx.serialization.json.*
import support.*

@Serializable class A(val x: Int)
inline fun <reified T> f(v: T) = Json.encodeToString(v)
inline fun <reified T> g(s: String) = Json.decodeFromString<T>(s)
fun q() = f(A(1)) + f(listOf(A(1), null)) + f(mapOf(1 to A(4))) + g<A>("{\"x\":4}").x + g<List<A?>>("[null]") + f<A?>(null) + f(1) + f("a") + f(1 to 2) + f<Any?>(null)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(q().length)),
).joinToString()
