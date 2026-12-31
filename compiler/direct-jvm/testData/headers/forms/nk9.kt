package forms.nk9
fun f(g: (() -> Unit)?) { (g ?: { 1 })() }
