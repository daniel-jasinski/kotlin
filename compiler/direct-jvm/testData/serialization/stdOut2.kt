import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: MutableList<out Int>, val b: Array<out String>, val c: MutableList<in Int>)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(mutableListOf(1), arrayOf("a"), mutableListOf(1))),
).joinToString()
