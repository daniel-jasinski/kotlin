package forms.nw8
class I(val m: (() -> String?)?)
fun o(m: String?) = I(m?.let { { it } })
