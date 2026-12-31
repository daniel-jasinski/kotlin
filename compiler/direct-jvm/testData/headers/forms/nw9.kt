package forms.nw9
class I(val m: (() -> String?)?)
fun o(m: String?) = I(m = m?.let { { it } })
