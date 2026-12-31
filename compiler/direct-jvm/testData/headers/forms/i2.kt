package forms.i2
fun interface MF { fun a(h: Int): Int }
fun f(m: MF = { it }): MF { var x: MF = { 1 }; x = { it + 2 }; if (m === x) return { it * 3 }; return x }
