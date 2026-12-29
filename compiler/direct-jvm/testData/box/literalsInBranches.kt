// WITH_STDLIB
// A literal in a branch takes the type of the place, and is boxed as that type.
fun byte(x: Byte?): Any = x!!
fun long(x: Long?): Any = x!!
fun ubyte(x: UByte?): Any = x!!
fun ulong(x: ULong?): Any = x!!
fun bare(x: UByte) = x
fun any(x: Any): Any = x

fun kind(x: Any) = x::class.simpleName

fun box(): String {
    val c = listOf(1).size == 1
    val none: Byte? = null
    val kinds = listOf(
        byte(if (c) 1 else 2), long(when { c -> 1; else -> 2 }), ubyte(if (c) 255u else 0u), ulong(if (c) 1u else 2u),
        bare(if (c) 1u else 2u), any(if (c) 1 else 2), any(if (c) 1u else 2u), byte(none ?: 5), byte(if (c) 1 else null),
    ).joinToString { kind(it)!! }
    val boxed: Int? = 1
    val classes = "${boxed!!::class.java == Int::class.javaObjectType} ${1::class.java == Int::class.javaPrimitiveType} ${listOf(1)[0]::class.java == Int::class.javaObjectType}"
    val all = "$kinds $classes"
    return if (all == "Byte, Long, UByte, ULong, UByte, Int, UInt, Byte, Byte true true true") "OK" else all
}
