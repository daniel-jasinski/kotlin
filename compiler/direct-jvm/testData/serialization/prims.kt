import kotlinx.serialization.*
import kotlinx.serialization.builtins.*
import support.*

@Serializable class A(val a: Byte = 1, val b: Short = 2, val c: Int = 3, val d: Long = 4, val e: Char = 'c', val f: Boolean = true, val g: String = "g", val h: Unit = Unit, val i: UByte = 1u, val j: UShort = 2u, val k: UInt = 3u, val l: ULong = 4u, val m: Byte? = null, val n: Char? = 'd', val o: Boolean? = null, val p: Long? = 5, val q: Unit? = null)

fun box(): String = listOf(
    roundTrip(A.serializer(), A()),
    roundTrip(A.serializer(), A(2,3,4,5,'d',false,"h",Unit,2u,3u,4u,5u,1,'e',true,null,Unit)),
).joinToString()
