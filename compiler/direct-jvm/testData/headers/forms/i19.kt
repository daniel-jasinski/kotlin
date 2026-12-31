package forms.i19
fun interface MF { fun a(h: Int): Int }
fun f(): () -> MF = { { it } }
