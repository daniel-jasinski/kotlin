// K2: unresolved reference 'it'.
fun interface MF { fun a(h: Int): Int }
fun i(m: MF?): MF = try { { it } } catch (e: Exception) { { 1 } }
