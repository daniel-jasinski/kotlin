package forms.k16
fun interface MF { fun a(h: Int): Int }
fun f(b: Boolean?): MF = if (b == null) { println(); { it } } else if (b) { { it } } else throw Error()
