package forms.i22
fun interface MF { fun a(h: Int): Int }
val x = (fun(): MF { return { it } })()
