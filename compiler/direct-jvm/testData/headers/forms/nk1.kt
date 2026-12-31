package forms.nk1
class L { fun s() = "a" }
fun f(g: (L.() -> String)?, l: L) = (g ?: { s() }).invoke(l)
