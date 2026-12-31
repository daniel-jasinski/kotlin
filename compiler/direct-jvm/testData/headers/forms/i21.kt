package forms.i21
fun interface MF { fun a(h: Int): Int }
fun f(b: Boolean) { val m: MF; if (b) m = { it } else m = { 1 }; m.a(1) }
