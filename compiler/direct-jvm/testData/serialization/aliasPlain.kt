import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

typealias L<T> = List<T>
typealias M = Map<String, L<Int>>
@Serializable class A(val d: L<String>, val m: M?)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(listOf("a"), mapOf("a" to listOf(1)))),
).joinToString()
