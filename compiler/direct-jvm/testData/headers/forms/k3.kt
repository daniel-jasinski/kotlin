package forms.k3
fun interface MF { fun a(h: Int): Int }
fun h(m: MF?): MF = m ?: { x: Int -> x }
