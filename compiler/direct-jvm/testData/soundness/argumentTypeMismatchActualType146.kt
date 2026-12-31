// K2: argument type mismatch: actual type is '() -> ??? (Unknown lambda return type)', but 'MF' was expected.
fun interface MF { fun a(h: Int): Int }
val m = listOf<MF>({ it }, { it + 1 })
