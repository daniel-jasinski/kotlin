package forms.nk11
fun f(g: ((String) -> Int)?) = g ?: { it.length }
