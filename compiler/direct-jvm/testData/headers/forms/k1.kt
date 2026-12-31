package forms.k1
fun interface MF { fun a(h: Int): Int }
fun h(m: MF?): MF = m ?: { it }
