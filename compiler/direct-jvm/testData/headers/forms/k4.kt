package forms.k4
fun interface MF { fun a(h: Int): Int }
fun h(m: MF?): MF { return m ?: { 1 } }
