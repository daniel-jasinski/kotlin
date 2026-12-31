package forms.nk2
fun f(g: ((String) -> Int)?) = (g ?: { it.length })("abc")
