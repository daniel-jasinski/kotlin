// K2: unresolved reference 'it'.
fun interface MF { fun a(h: Int): Int }
val m: List<MF> = listOf({ it }, { it + 1 })
