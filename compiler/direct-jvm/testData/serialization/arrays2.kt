import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@OptIn(ExperimentalUnsignedTypes::class) @Serializable class A(val a: Array<String>, val b: Array<Int?>, val c: IntArray = intArrayOf(1), val u: UIntArray = uintArrayOf(3u), val b2: Array<List<Int>> = arrayOf(listOf(1)), val bo: BooleanArray? = null)

fun box(): String = listOf(
    roundTrip(A.serializer(), A(arrayOf("a"), arrayOf(1, null))),
    roundTrip(A.serializer(), A(arrayOf("a"), arrayOf(1, null), intArrayOf(2), uintArrayOf(4u), arrayOf(), booleanArrayOf(true))),
).joinToString()
