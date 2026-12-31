package forms.nk8
fun f(g: (() -> Unit)?) { val h = g ?: { 1 }; h() }
