package forms.nk3
fun f(g: ((String) -> Int)?) = (g ?: { s -> s.length })("abc")
