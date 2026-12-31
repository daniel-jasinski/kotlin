import kotlinx.serialization.*
import java.util.Date

@Serializable class A(val a: Array<String>, val b: Array<Int?>, val c: IntArray = intArrayOf(1), val d: Array<Array<Date?>>? = null, val u: UIntArray = uintArrayOf(3u), val b2: Array<List<Int>> = arrayOf(listOf(1)), val bo: BooleanArray? = null)
